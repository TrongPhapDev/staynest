package vn.staynest.feature.stats;

import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;

@Service
@PreAuthorize("hasRole('ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class AdminStatsService {
    private final AdminStatsTransactions transactions;

    public AdminStatsService(AdminStatsTransactions transactions) {
        this.transactions = transactions;
    }

    public AdminStatsResponse report(String from, String to) {
        var query = AdminStatsQuery.parse(from, to);
        try {
            return transactions.report(query);
        } catch (DataAccessException | TransactionException ex) {
            throw new ResourceConflictException("Chưa thể lấy thống kê, vui lòng thử lại", ex);
        }
    }
}
