package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.*;
import com.example.expense_tracker.exception.ResourceNotFoundException;
import com.example.expense_tracker.model.*;
import com.example.expense_tracker.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class GroupSharingService {

    private static final BigDecimal CENT = new BigDecimal("0.01");

    private final ExpenseGroupRepository groupRepository;
    private final SharedExpenseRepository sharedExpenseRepository;
    private final SettlementRepository settlementRepository;
    private final UserRepository userRepository;
    private final BudgetService budgetService;
    private final ApplicationEventPublisher eventPublisher;

    public GroupSharingService(
            ExpenseGroupRepository groupRepository,
            SharedExpenseRepository sharedExpenseRepository,
            SettlementRepository settlementRepository,
            UserRepository userRepository,
            BudgetService budgetService,
            ApplicationEventPublisher eventPublisher) {
        this.groupRepository = groupRepository;
        this.sharedExpenseRepository = sharedExpenseRepository;
        this.settlementRepository = settlementRepository;
        this.userRepository = userRepository;
        this.budgetService = budgetService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public GroupResponse createGroup(CreateGroupRequest request, String ownerEmail) {
        User owner = user(ownerEmail);
        ExpenseGroup group = new ExpenseGroup();
        group.setName(request.name().trim());
        group.setOwner(owner);
        group.getMembers().add(owner);
        return toGroupResponse(groupRepository.save(group));
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> listGroups(String email) {
        return groupRepository.findDistinctByMembersEmailOrderByNameAsc(email).stream()
                .map(this::toGroupResponse)
                .toList();
    }

    @Transactional
    public GroupResponse addMember(Long groupId, AddGroupMemberRequest request, String requesterEmail) {
        ExpenseGroup group = memberGroup(groupId, requesterEmail);
        User member = user(request.email());
        boolean added = group.getMembers().add(member);
        ExpenseGroup saved = groupRepository.save(group);
        if (added) {
            User addedBy = memberByEmail(group, requesterEmail);
            eventPublisher.publishEvent(new GroupMemberAddedEvent(
                    member.getEmail(),
                    member.getName(),
                    group.getName(),
                    addedBy.getName()));
        }
        return toGroupResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SharedExpenseResponse> listSharedExpenses(Long groupId, String email) {
        memberGroup(groupId, email);
        return sharedExpenseRepository.findByGroupIdOrderByDateDescIdDesc(groupId).stream()
                .map(this::toSharedExpenseResponse)
                .toList();
    }

    @Transactional
    public SharedExpenseResponse createSharedExpense(
            Long groupId,
            SharedExpenseRequest request,
            String requesterEmail) {
        ExpenseGroup group = memberGroupForUpdate(groupId, requesterEmail);
        User payer = memberByEmail(group, request.payerEmail());

        List<ResolvedShare> shares = resolveShares(request);

        SharedExpense expense = new SharedExpense();
        expense.setDescription(request.description().trim());
        String category = request.category() == null || request.category().isBlank()
                ? "Other"
                : request.category().trim();
        expense.setCategory(category);
        expense.setTotalAmount(currencyAmount(request.totalAmount()));
        expense.setDate(request.date());
        expense.setGroup(group);
        expense.setPayer(payer);

        for (ResolvedShare resolvedShare : shares) {
            ExpenseShare share = new ExpenseShare();
            share.setSharedExpense(expense);
            share.setUser(memberByEmail(group, resolvedShare.userEmail()));
            share.setAmount(resolvedShare.amount());
            expense.getShares().add(share);
        }

        SharedExpense saved = sharedExpenseRepository.save(expense);
        return toSharedExpenseResponse(
                saved,
                budgetService.groupBudgetWarning(
                        groupId, category, saved.getDate()));
    }

    @Transactional(readOnly = true)
    public List<BalanceResponse> balances(Long groupId, String email) {
        ExpenseGroup group = memberGroup(groupId, email);
        return calculateBalances(group).values().stream()
                .filter(value -> value.amount().compareTo(CENT) >= 0)
                .toList();
    }

    @Transactional
    public SettlementResponse settle(Long groupId, SettlementRequest request, String fromEmail) {
        ExpenseGroup group = memberGroupForUpdate(groupId, fromEmail);
        User from = memberByEmail(group, fromEmail);
        User to = memberByEmail(group, request.toUserEmail());
        if (from.getId().equals(to.getId())) {
            throw new IllegalArgumentException("A user cannot settle with themselves");
        }

        BigDecimal owed = calculateBalances(group).values().stream()
                .filter(balance -> balance.debtorEmail().equalsIgnoreCase(from.getEmail()))
                .filter(balance -> balance.creditorEmail().equalsIgnoreCase(to.getEmail()))
                .map(BalanceResponse::amount)
                .findFirst()
                .orElse(BigDecimal.ZERO);
        if (request.amount().compareTo(owed) > 0) {
            throw new IllegalArgumentException("Settlement cannot be greater than the current amount owed");
        }

        Settlement settlement = new Settlement();
        settlement.setGroup(group);
        settlement.setFromUser(from);
        settlement.setToUser(to);
        settlement.setAmount(request.amount().setScale(2));
        settlement.setNote(request.note());
        settlement.setCreatedAt(LocalDateTime.now());
        Settlement saved = settlementRepository.save(settlement);
        eventPublisher.publishEvent(new SettlementRecordedEvent(
                group.getName(),
                from.getName(),
                from.getEmail(),
                to.getName(),
                to.getEmail(),
                saved.getAmount()));
        return toSettlementResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> settlements(Long groupId, String email) {
        memberGroup(groupId, email);
        return settlementRepository.findByGroupIdOrderByCreatedAtDesc(groupId).stream()
                .map(this::toSettlementResponse)
                .toList();
    }

    private Map<Pair, BalanceResponse> calculateBalances(ExpenseGroup group) {
        Map<Pair, BigDecimal> net = new HashMap<>();
        for (SharedExpense expense : sharedExpenseRepository.findByGroupIdOrderByDateDescIdDesc(group.getId())) {
            for (ExpenseShare share : expense.getShares()) {
                if (!share.getUser().getId().equals(expense.getPayer().getId())) {
                    addDirected(net, share.getUser(), expense.getPayer(), share.getAmount());
                }
            }
        }
        for (Settlement settlement : settlementRepository.findByGroupIdOrderByCreatedAtDesc(group.getId())) {
            addDirected(net, settlement.getFromUser(), settlement.getToUser(), settlement.getAmount().negate());
        }

        Map<Pair, BalanceResponse> result = new HashMap<>();
        for (Map.Entry<Pair, BigDecimal> entry : net.entrySet()) {
            BigDecimal value = entry.getValue().setScale(2);
            if (value.signum() == 0) {
                continue;
            }
            User first = entry.getKey().first;
            User second = entry.getKey().second;
            User debtor = value.signum() > 0 ? first : second;
            User creditor = value.signum() > 0 ? second : first;
            result.put(entry.getKey(), new BalanceResponse(
                    debtor.getEmail(), debtor.getName(),
                    creditor.getEmail(), creditor.getName(), value.abs()));
        }
        return result;
    }

    private void addDirected(Map<Pair, BigDecimal> net, User debtor, User creditor, BigDecimal amount) {
        if (amount.signum() == 0 || debtor.getId().equals(creditor.getId())) {
            return;
        }
        Pair pair = debtor.getId() < creditor.getId()
                ? new Pair(debtor, creditor)
                : new Pair(creditor, debtor);
        BigDecimal signedAmount = debtor.getId().equals(pair.first.getId()) ? amount : amount.negate();
        net.merge(pair, signedAmount, BigDecimal::add);
    }

    private ExpenseGroup memberGroup(Long id, String email) {
        ExpenseGroup group = groupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
        return requireMember(group, email);
    }

    private ExpenseGroup memberGroupForUpdate(Long id, String email) {
        ExpenseGroup group = groupRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
        return requireMember(group, email);
    }

    private ExpenseGroup requireMember(ExpenseGroup group, String email) {
        if (group.getMembers().stream().noneMatch(member -> member.getEmail().equalsIgnoreCase(email))) {
            throw new ResourceNotFoundException("You are not a member of this group");
        }
        return group;
    }

    private User memberByEmail(ExpenseGroup group, String email) {
        return group.getMembers().stream()
                .filter(member -> member.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User is not a member of this group"));
    }

    private User user(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private List<ResolvedShare> resolveShares(SharedExpenseRequest request) {
        Map<String, SharedExpenseRequest.ShareRequest> uniqueShares =
                new LinkedHashMap<>();
        for (SharedExpenseRequest.ShareRequest share : request.shares()) {
            String key = share.userEmail().toLowerCase(Locale.ROOT);
            if (uniqueShares.putIfAbsent(key, share) != null) {
                throw new IllegalArgumentException(
                        "Each group member may appear only once in shares");
            }
        }

        SharedExpenseRequest.SplitType splitType = request.splitType() == null
                ? SharedExpenseRequest.SplitType.AMOUNT
                : request.splitType();
        BigDecimal total = currencyAmount(request.totalAmount());

        if (splitType == SharedExpenseRequest.SplitType.AMOUNT) {
            List<ResolvedShare> shares = new ArrayList<>();
            BigDecimal shareTotal = BigDecimal.ZERO;
            for (SharedExpenseRequest.ShareRequest share : uniqueShares.values()) {
                if (share.amount() == null
                        || share.amount().signum() <= 0
                        || share.percentage() != null) {
                    throw new IllegalArgumentException(
                            "Each amount split must have a positive amount only");
                }
                BigDecimal amount = currencyAmount(share.amount());
                shares.add(new ResolvedShare(share.userEmail(), amount));
                shareTotal = shareTotal.add(amount);
            }
            if (shareTotal.compareTo(total) != 0) {
                throw new IllegalArgumentException(
                        "Share amounts must add up exactly to the total amount");
            }
            return shares;
        }

        BigDecimal percentageTotal = BigDecimal.ZERO;
        List<PercentageShare> percentageShares = new ArrayList<>();
        for (SharedExpenseRequest.ShareRequest share : uniqueShares.values()) {
            if (share.percentage() == null
                    || share.percentage().signum() <= 0
                    || share.amount() != null) {
                throw new IllegalArgumentException(
                        "Each percentage split must have a positive percentage only");
            }
            percentageTotal = percentageTotal.add(share.percentage());
            BigDecimal exactAmount = total
                    .multiply(share.percentage())
                    .movePointLeft(2);
            BigDecimal roundedDown = exactAmount.setScale(2, RoundingMode.DOWN);
            percentageShares.add(new PercentageShare(
                    share.userEmail(),
                    roundedDown,
                    exactAmount.subtract(roundedDown)));
        }
        if (percentageTotal.compareTo(new BigDecimal("100")) != 0) {
            throw new IllegalArgumentException(
                    "Share percentages must add up to 100");
        }

        BigDecimal allocated = percentageShares.stream()
                .map(PercentageShare::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int remainingCents = total.subtract(allocated)
                .movePointRight(2)
                .intValueExact();
        List<Integer> centRecipients = new ArrayList<>();
        for (int index = 0; index < percentageShares.size(); index++) {
            centRecipients.add(index);
        }
        centRecipients.sort(Comparator.comparing(
                (Integer index) -> percentageShares.get(index).fractionalCent())
                .reversed());

        Set<Integer> receiveExtraCent = new HashSet<>(
                centRecipients.subList(0, remainingCents));
        List<ResolvedShare> resolved = new ArrayList<>();
        for (int index = 0; index < percentageShares.size(); index++) {
            PercentageShare share = percentageShares.get(index);
            BigDecimal amount = receiveExtraCent.contains(index)
                    ? share.amount().add(CENT)
                    : share.amount();
            resolved.add(new ResolvedShare(share.userEmail(), amount));
        }
        return resolved;
    }

    private BigDecimal currencyAmount(BigDecimal amount) {
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Amounts must have no more than two decimal places");
        }
    }

    private GroupResponse toGroupResponse(ExpenseGroup group) {
        return new GroupResponse(group.getId(), group.getName(), group.getOwner().getEmail(),
                group.getMembers().stream()
                        .sorted(Comparator.comparing(User::getName))
                        .map(member -> new GroupResponse.MemberResponse(member.getId(), member.getName(), member.getEmail()))
                        .toList());
    }

    private SharedExpenseResponse toSharedExpenseResponse(SharedExpense expense) {
        return toSharedExpenseResponse(expense, null);
    }

    private SharedExpenseResponse toSharedExpenseResponse(
            SharedExpense expense,
            String budgetWarning) {
        return new SharedExpenseResponse(
                expense.getId(),
                expense.getDescription(),
                expense.getCategory(),
                expense.getTotalAmount(),
                expense.getDate(),
                member(expense.getPayer()),
                expense.getShares().stream()
                        .map(share -> new SharedExpenseResponse.Share(member(share.getUser()), share.getAmount()))
                        .toList(), budgetWarning);
    }

    private SharedExpenseResponse.Member member(User user) {
        return new SharedExpenseResponse.Member(user.getId(), user.getName(), user.getEmail());
    }

    private SettlementResponse toSettlementResponse(Settlement settlement) {
        return new SettlementResponse(settlement.getId(), settlement.getFromUser().getEmail(), settlement.getToUser().getEmail(),
                settlement.getAmount(), settlement.getNote(), settlement.getCreatedAt());
    }

    private record Pair(User first, User second) {
    }

    private record ResolvedShare(String userEmail, BigDecimal amount) {
    }

    private record PercentageShare(
            String userEmail,
            BigDecimal amount,
            BigDecimal fractionalCent) {
    }
}
