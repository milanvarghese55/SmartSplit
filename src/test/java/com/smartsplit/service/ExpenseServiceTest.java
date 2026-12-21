package com.smartsplit.service;

import com.smartsplit.domain.Expense;
import com.smartsplit.domain.GroupMember;
import com.smartsplit.domain.SplitType;
import com.smartsplit.domain.User;
import com.smartsplit.dto.expense.CreateExpenseRequest;
import com.smartsplit.dto.expense.ExpenseResponse;
import com.smartsplit.dto.expense.SplitInput;
import com.smartsplit.exception.BadRequestException;
import com.smartsplit.exception.ForbiddenException;
import com.smartsplit.repo.ExpenseRepository;
import com.smartsplit.repo.GroupMemberRepository;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private GroupMemberRepository memberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GroupAccessService groupAccessService;
    @Mock
    private CurrentUserService currentUserService;

    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseService(
                expenseRepository,
                memberRepository,
                userRepository,
                groupAccessService,
                currentUserService,
                new SplitCalculator()
        );
    }

    @Test
    void createEqualExpensePersistsRemainderAwareSplits() {
        stubHappyPathMembers();
        when(expenseRepository.save(any(Expense.class))).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setId(99L);
            return expense;
        });
        stubUsers();

        CreateExpenseRequest request = new CreateExpenseRequest(
                "Dinner",
                1000L,
                1L,
                SplitType.EQUAL,
                LocalDate.of(2026, 6, 1),
                List.of(1L, 2L, 3L),
                null
        );

        ExpenseResponse response = expenseService.create(7L, request);

        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        Expense saved = captor.getValue();
        assertEquals(1000, saved.getSplits().stream().mapToLong(split -> split.getAmountCents()).sum());
        assertEquals(3, saved.getSplits().size());
        assertEquals(99L, response.id());
        assertEquals(1000, response.splits().stream().mapToLong(split -> split.amountCents()).sum());
    }

    @Test
    void rejectsNonMemberPayer() {
        when(currentUserService.requireUserId()).thenReturn(1L);
        doThrow(new ForbiddenException("Payer must be a member of the group"))
                .when(groupAccessService).requireMemberUser(7L, 99L, "Payer");

        CreateExpenseRequest request = new CreateExpenseRequest(
                "Taxi",
                2500L,
                99L,
                SplitType.EQUAL,
                LocalDate.now(),
                List.of(1L, 2L),
                null
        );

        assertThrows(ForbiddenException.class, () -> expenseService.create(7L, request));
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void rejectsExactSplitsThatDoNotSumToAmount() {
        stubHappyPathMembers();
        CreateExpenseRequest request = new CreateExpenseRequest(
                "Groceries",
                1000L,
                1L,
                SplitType.EXACT,
                LocalDate.now(),
                null,
                List.of(
                        new SplitInput(1L, 400L, null),
                        new SplitInput(2L, 400L, null)
                )
        );

        assertThrows(BadRequestException.class, () -> expenseService.create(7L, request));
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void rejectsZeroAmount() {
        when(currentUserService.requireUserId()).thenReturn(1L);
        CreateExpenseRequest request = new CreateExpenseRequest(
                "Free snack",
                0L,
                1L,
                SplitType.EQUAL,
                LocalDate.now(),
                List.of(1L),
                null
        );
        assertThrows(BadRequestException.class, () -> expenseService.create(7L, request));
    }

    @Test
    void percentageExpenseStoresBasisPoints() {
        stubHappyPathMembers();
        when(expenseRepository.save(any(Expense.class))).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setId(5L);
            return expense;
        });
        stubUsers();

        CreateExpenseRequest request = new CreateExpenseRequest(
                "Hotel",
                10000L,
                1L,
                SplitType.PERCENTAGE,
                LocalDate.now(),
                null,
                List.of(
                        new SplitInput(1L, null, new BigDecimal("50.00")),
                        new SplitInput(2L, null, new BigDecimal("50.00"))
                )
        );

        ExpenseResponse response = expenseService.create(7L, request);
        assertEquals(2, response.splits().size());
        assertEquals(10000, response.splits().stream().mapToLong(split -> split.amountCents()).sum());
    }

    private void stubHappyPathMembers() {
        when(currentUserService.requireUserId()).thenReturn(1L);
        when(memberRepository.findByGroupIdOrderByJoinedAtAsc(7L)).thenReturn(List.of(
                member(1L), member(2L), member(3L)
        ));
    }

    private void stubUsers() {
        when(userRepository.findAllById(any())).thenReturn(List.of(
                user(1L, "Alice"),
                user(2L, "Bob"),
                user(3L, "Carol")
        ));
    }

    private GroupMember member(Long userId) {
        GroupMember member = new GroupMember();
        member.setGroupId(7L);
        member.setUserId(userId);
        return member;
    }

    private User user(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setDisplayName(name);
        user.setEmail(name.toLowerCase() + "@example.com");
        return user;
    }
}
