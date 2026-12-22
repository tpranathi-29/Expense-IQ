package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.AddGroupMemberRequest;
import com.example.expense_tracker.dto.BalanceResponse;
import com.example.expense_tracker.dto.SettlementRequest;
import com.example.expense_tracker.dto.SharedExpenseRequest;
import com.example.expense_tracker.model.ExpenseGroup;
import com.example.expense_tracker.model.ExpenseShare;
import com.example.expense_tracker.model.Settlement;
import com.example.expense_tracker.model.SharedExpense;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.ExpenseGroupRepository;
import com.example.expense_tracker.repository.SettlementRepository;
import com.example.expense_tracker.repository.SharedExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GroupSharingServiceTest {

    private static final Long GROUP_ID = 10L;

    @Mock
    private ExpenseGroupRepository groupRepository;

    @Mock
    private SharedExpenseRepository sharedExpenseRepository;

    @Mock
    private SettlementRepository settlementRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BudgetService budgetService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private GroupSharingService service;

    private User alice;
    private User bob;
    private User carol;
    private ExpenseGroup group;

    @BeforeEach
    void setUp() {
        alice = user(1L, "alice@example.com", "Alice");
        bob = user(2L, "bob@example.com", "Bob");
        carol = user(3L, "carol@example.com", "Carol");

        group = new ExpenseGroup();
        group.setId(GROUP_ID);
        group.setName("Trip");
        group.setOwner(alice);
        group.setMembers(new HashSet<>(List.of(alice, bob, carol)));
    }

    @Test
    void rejectsSharedExpenseWhenSharesDoNotEqualTotal() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));

        SharedExpenseRequest request = new SharedExpenseRequest(
                "Dinner",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 11, 26),
                alice.getEmail(),
                List.of(new SharedExpenseRequest.ShareRequest(
                        bob.getEmail(),
                        new BigDecimal("90.00"))),
                null);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createSharedExpense(
                        GROUP_ID, request, alice.getEmail()));
        verify(sharedExpenseRepository, never()).save(any(SharedExpense.class));
    }

    @Test
    void acceptsUnequalAmountSplits() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));
        when(sharedExpenseRepository.save(any(SharedExpense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        SharedExpenseRequest request = new SharedExpenseRequest(
                "Dinner",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 11, 26),
                alice.getEmail(),
                List.of(
                        new SharedExpenseRequest.ShareRequest(
                                bob.getEmail(), new BigDecimal("25.00")),
                        new SharedExpenseRequest.ShareRequest(
                                carol.getEmail(), new BigDecimal("75.00"))),
                null);

        service.createSharedExpense(GROUP_ID, request, alice.getEmail());

        org.mockito.ArgumentCaptor<SharedExpense> savedExpense =
                org.mockito.ArgumentCaptor.forClass(SharedExpense.class);
        verify(sharedExpenseRepository).save(savedExpense.capture());
        assertEquals(
                List.of("25.00", "75.00"),
                savedExpense.getValue().getShares().stream()
                        .map(share -> share.getAmount().toPlainString())
                        .toList());
    }

    @Test
    void createsPercentageSharesAndDistributesRoundingCentsExactly() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));
        when(sharedExpenseRepository.save(any(SharedExpense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        SharedExpenseRequest request = new SharedExpenseRequest(
                "Dinner",
                new BigDecimal("12.01"),
                LocalDate.of(2026, 11, 26),
                alice.getEmail(),
                List.of(
                        new SharedExpenseRequest.ShareRequest(
                                alice.getEmail(), null, new BigDecimal("25")),
                        new SharedExpenseRequest.ShareRequest(
                                bob.getEmail(), null, new BigDecimal("35")),
                        new SharedExpenseRequest.ShareRequest(
                                carol.getEmail(), null, new BigDecimal("40"))),
                null,
                SharedExpenseRequest.SplitType.PERCENTAGE);

        service.createSharedExpense(GROUP_ID, request, alice.getEmail());

        org.mockito.ArgumentCaptor<SharedExpense> savedExpense =
                org.mockito.ArgumentCaptor.forClass(SharedExpense.class);
        verify(sharedExpenseRepository).save(savedExpense.capture());
        assertEquals(
                List.of("3.00", "4.20", "4.81"),
                savedExpense.getValue().getShares().stream()
                        .map(share -> share.getAmount().toPlainString())
                        .toList());
    }

    @Test
    void rejectsPercentageSharesThatDoNotTotalOneHundred() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));
        SharedExpenseRequest request = new SharedExpenseRequest(
                "Dinner",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 11, 26),
                alice.getEmail(),
                List.of(new SharedExpenseRequest.ShareRequest(
                        bob.getEmail(), null, new BigDecimal("99"))),
                null,
                SharedExpenseRequest.SplitType.PERCENTAGE);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createSharedExpense(
                        GROUP_ID, request, alice.getEmail()));
        verify(sharedExpenseRepository, never()).save(any(SharedExpense.class));
    }

    @Test
    void publishesAnEventWhenANewMemberIsAdded() {
        User dave = user(4L, "dave@example.com", "Dave");
        when(groupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail(dave.getEmail()))
                .thenReturn(Optional.of(dave));
        when(groupRepository.save(group)).thenReturn(group);

        service.addMember(
                GROUP_ID,
                new AddGroupMemberRequest(dave.getEmail()),
                alice.getEmail());

        org.mockito.ArgumentCaptor<GroupMemberAddedEvent> event =
                org.mockito.ArgumentCaptor.forClass(GroupMemberAddedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertEquals(dave.getEmail(), event.getValue().recipientEmail());
        assertEquals("Trip", event.getValue().groupName());
        assertEquals("Alice", event.getValue().addedByName());
    }

    @Test
    void rejectsSettlementAboveCurrentDebt() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));
        when(sharedExpenseRepository.findByGroupIdOrderByDateDescIdDesc(GROUP_ID))
                .thenReturn(List.of(sharedExpense(alice, share(bob, "10.00"))));
        when(settlementRepository.findByGroupIdOrderByCreatedAtDesc(GROUP_ID))
                .thenReturn(List.of());

        SettlementRequest request = new SettlementRequest(
                alice.getEmail(),
                new BigDecimal("10.01"),
                null);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.settle(GROUP_ID, request, bob.getEmail()));
        verify(settlementRepository, never()).save(any(Settlement.class));
    }

    @Test
    void publishesAnEventWhenASettlementIsRecorded() {
        when(groupRepository.findByIdForUpdate(GROUP_ID))
                .thenReturn(Optional.of(group));
        when(sharedExpenseRepository.findByGroupIdOrderByDateDescIdDesc(GROUP_ID))
                .thenReturn(List.of(sharedExpense(alice, share(bob, "10.00"))));
        when(settlementRepository.findByGroupIdOrderByCreatedAtDesc(GROUP_ID))
                .thenReturn(List.of());
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.settle(
                GROUP_ID,
                new SettlementRequest(alice.getEmail(), new BigDecimal("5.00"), null),
                bob.getEmail());

        org.mockito.ArgumentCaptor<SettlementRecordedEvent> event =
                org.mockito.ArgumentCaptor.forClass(SettlementRecordedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertEquals(bob.getEmail(), event.getValue().payerEmail());
        assertEquals(alice.getEmail(), event.getValue().recipientEmail());
        assertEquals(new BigDecimal("5.00"), event.getValue().amount());
    }

    @Test
    void calculatesBalancesAfterApplyingPreviousSettlements() {
        when(groupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
        when(sharedExpenseRepository.findByGroupIdOrderByDateDescIdDesc(GROUP_ID))
                .thenReturn(List.of(sharedExpense(
                        alice,
                        share(bob, "25.00"),
                        share(carol, "5.00"))));
        when(settlementRepository.findByGroupIdOrderByCreatedAtDesc(GROUP_ID))
                .thenReturn(List.of(settlement(bob, alice, "10.00")));

        Map<String, BigDecimal> amountsByDebtor = service
                .balances(GROUP_ID, alice.getEmail())
                .stream()
                .collect(Collectors.toMap(
                        BalanceResponse::debtorEmail,
                        BalanceResponse::amount));

        assertEquals(new BigDecimal("15.00"), amountsByDebtor.get(bob.getEmail()));
        assertEquals(new BigDecimal("5.00"), amountsByDebtor.get(carol.getEmail()));
    }

    private User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private ExpenseShare share(User user, String amount) {
        ExpenseShare share = new ExpenseShare();
        share.setUser(user);
        share.setAmount(new BigDecimal(amount));
        return share;
    }

    private SharedExpense sharedExpense(User payer, ExpenseShare... shares) {
        SharedExpense expense = new SharedExpense();
        expense.setPayer(payer);
        expense.setShares(List.of(shares));
        return expense;
    }

    private Settlement settlement(User from, User to, String amount) {
        Settlement settlement = new Settlement();
        settlement.setFromUser(from);
        settlement.setToUser(to);
        settlement.setAmount(new BigDecimal(amount));
        return settlement;
    }
}
