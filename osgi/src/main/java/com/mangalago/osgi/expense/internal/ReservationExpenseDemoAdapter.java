package com.mangalago.osgi.expense.internal;

import com.mangalago.osgi.expense.IReservationExpense;
import com.mangalago.osgi.persistence.DemoDatabase;
import com.mangalago.osgi.reservation.IReservationPlanning.ReservationKey;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Fallback ledger for the Penang demo when the Module 3 bundle is absent. */
@Component(service = IReservationExpense.class, property = "service.ranking:Integer=-100")
public final class ReservationExpenseDemoAdapter implements IReservationExpense {
    private static final BigDecimal CENT = new BigDecimal("0.01");
    private final DemoDatabase database;

    @Activate
    public ReservationExpenseDemoAdapter(@Reference DemoDatabase database) throws SQLException {
        this.database = database;
        database.update("""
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
    public ExpenseSyncResult upsertReservationExpense(ReservationExpense expense) throws SQLException {
        String memberIds = expense.splitMemberIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        boolean created = database.update("""
            insert into demo_reservation_expenses
                (trip_id, reservation_type, reservation_id, amount, payer_member_id, split_member_ids)
            values (?, ?, ?, ?, ?, ?)
            on conflict (trip_id, reservation_type, reservation_id) do nothing
            """, expense.tripId(), expense.reservation().type().name(), expense.reservation().id(),
            expense.amount(), expense.payerMemberId(), memberIds) == 1;
        ExpenseSyncResult receipt = findReservationExpense(expense.tripId(), expense.reservation()).orElseThrow();
        return new ExpenseSyncResult(receipt.reference(), created, receipt.amount(), receipt.payerMemberId(),
            receipt.shares(), receipt.demoMode());
    }

    @Override
    public Optional<ExpenseSyncResult> findReservationExpense(long tripId, ReservationKey key) throws SQLException {
        return database.queryOne("""
            select amount, payer_member_id, split_member_ids from demo_reservation_expenses
            where trip_id = ? and reservation_type = ? and reservation_id = ?
            """, row -> {
                BigDecimal amount = row.getBigDecimal("amount");
                List<Long> members = Arrays.stream(row.getString("split_member_ids").split(","))
                    .map(Long::valueOf).toList();
                return new ExpenseSyncResult(key.type() + ":" + key.id(), false, amount,
                    row.getLong("payer_member_id"), splitEvenly(amount, members), true);
            }, tripId, key.type().name(), key.id());
    }

    private static List<ExpenseSyncResult.Share> splitEvenly(BigDecimal amount, List<Long> members) {
        BigDecimal count = BigDecimal.valueOf(members.size());
        BigDecimal share = amount.divide(count, 2, RoundingMode.DOWN);
        int leftoverCents = amount.subtract(share.multiply(count)).movePointRight(2).intValueExact();
        List<ExpenseSyncResult.Share> shares = new ArrayList<>();
        for (int index = 0; index < members.size(); index++) {
            shares.add(new ExpenseSyncResult.Share(members.get(index), index < leftoverCents ? share.add(CENT) : share));
        }
        return shares;
    }
}
