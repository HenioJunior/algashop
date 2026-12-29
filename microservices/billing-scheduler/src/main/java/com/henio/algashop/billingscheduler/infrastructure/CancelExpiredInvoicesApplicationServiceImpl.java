package com.henio.algashop.billingscheduler.infrastructure;

import com.henio.algashop.billingscheduler.application.CancelExpiredInvoicesApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CancelExpiredInvoicesApplicationServiceImpl implements CancelExpiredInvoicesApplicationService {

    private final JdbcOperations jdbcOperations;

    private static final Duration EXPIRED_SINCE = Duration.ofDays(1);

    private static final String UNPAID_STATUS = "UNPAID";

    private static final String SELECT_EXPIRED_INVOICES_SQL = String.format("""
            select id, expires_at
            from invoices i
            where i.expires_at <= NOW() - INTERVAL '%d days'
              and i.status = ?
            """, EXPIRED_SINCE.toDays());

    @Override
    public void cancelExpiredInvoices() {
        List<UUID> invoiceIds = fetchExpiredInvoices();
        log.info("Found {} expired invoices", invoiceIds.size());
    }

    private List<UUID> fetchExpiredInvoices() {
        PreparedStatementSetter preparedStatementSetter = ps -> ps.setString(1, UNPAID_STATUS);

        RowMapper<UUID> mapper = (rs, _) -> rs.getObject("id", UUID.class);

        return jdbcOperations.query(SELECT_EXPIRED_INVOICES_SQL, preparedStatementSetter, mapper);
    }
}
