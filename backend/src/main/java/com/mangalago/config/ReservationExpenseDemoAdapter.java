package com.mangalago.config;

import com.mangalago.model.ExpenseSyncResult;
import com.mangalago.model.ReservationExpense;
import com.mangalago.model.ReservationKey;
import com.mangalago.service.IReservationExpense;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Local Penang demo only. Run without this profile once Shared Expenses is connected. */
@Component
@Profile("reservation-expense-demo")
@RequiredArgsConstructor
class ReservationExpenseDemoAdapter implements IReservationExpense {
    private static final BigDecimal CENT = new BigDecimal("0.01");
    private final JdbcTemplate jdbc;

    @PostConstruct
    void prepareLedger() {
        jdbc.execute("""
            create table if not exists demo_reservation_expenses (
                trip_id bigint not null references trips(id) on delete cascade,
                reservation_type varchar(10) not null,
                reservation_id bigint not null,
                amount numeric not null,
                payer_member_id bigint not null,
                split_member_ids text not null,
                primary key (trip_id, reservation_type, reservation_id)
            )
            """);
    }

    @Override
    public ExpenseSyncResult upsertReservationExpense(ReservationExpense expense) {
        String type = expense.reservation().type().name();
        Long id = expense.reservation().id();
        String memberIds = expense.splitMemberIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        boolean created = jdbc.update("""
            insert into demo_reservation_expenses
                (trip_id, reservation_type, reservation_id, amount, payer_member_id, split_member_ids)
            values (?, ?, ?, ?, ?, ?)
            on conflict (trip_id, reservation_type, reservation_id) do nothing
            """, expense.tripId(), type, id, expense.amount(), expense.payerMemberId(), memberIds) == 1;

        ExpenseSyncResult receipt = findReservationExpense(expense.tripId(), expense.reservation()).orElseThrow();
        return new ExpenseSyncResult(receipt.reference(), created, receipt.amount(),
            receipt.payerMemberId(), receipt.shares(), receipt.demoMode());
    }

    @Override
    public Optional<ExpenseSyncResult> findReservationExpense(Long tripId, ReservationKey key) {
        String type = key.type().name();
        Long id = key.id();
        return jdbc.query("""
            select amount, payer_member_id, split_member_ids from demo_reservation_expenses
            where trip_id = ? and reservation_type = ? and reservation_id = ?
            """, (row, index) -> {
                BigDecimal amount = row.getBigDecimal("amount");
                List<Long> members = Arrays.stream(row.getString("split_member_ids").split(","))
                    .map(Long::valueOf).toList();
                return new ExpenseSyncResult(type + ":" + id, false, amount,
                    row.getLong("payer_member_id"), splitEvenly(amount, members), true);
            }, tripId, type, id).stream().findFirst();
    }

    private List<ExpenseSyncResult.Share> splitEvenly(BigDecimal amount, List<Long> members) {
        BigDecimal count = BigDecimal.valueOf(members.size());
        BigDecimal share = amount.divide(count, 2, RoundingMode.DOWN);
        int leftoverCents = amount.subtract(share.multiply(count)).movePointRight(2).intValueExact();
        List<ExpenseSyncResult.Share> shares = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            shares.add(new ExpenseSyncResult.Share(members.get(i), i < leftoverCents ? share.add(CENT) : share));
        }
        return shares;
    }
}
