package com.ifpr.backend.repository;

import java.util.List;
import com.ifpr.backend.model.Transacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransacaoRepository extends JpaRepository<Transacao, Long> {
    String SUMMARY_FILTER = " from Transacao t left join t.category c where (t.wallet.owner.id = :userId or exists (select m.id from WalletMember m where m.wallet = t.wallet and m.user.id = :userId)) and (cast(:walletId as long) is null or t.wallet.id = :walletId) and (cast(:startDate as LocalDate) is null or t.date >= :startDate) and (cast(:endDate as LocalDate) is null or t.date <= :endDate) and (cast(:completed as boolean) is null or t.completed = :completed)";
    interface SummaryTotals extends Totals { long getTransactionCount(); }
    interface CategoryTotal { Long getCategoryId(); String getCategoryName(); com.ifpr.backend.model.TipoTransacao getType(); java.math.BigDecimal getTotal(); long getTransactionCount(); }
    interface MonthTotal { Integer getYearValue(); Integer getMonthValue(); java.math.BigDecimal getIncome(); java.math.BigDecimal getExpense(); }
    @Query("select coalesce(sum(case when t.type = com.ifpr.backend.model.TipoTransacao.RECEITA then t.amount else 0 end),0) as income, coalesce(sum(case when t.type = com.ifpr.backend.model.TipoTransacao.DESPESA then t.amount else 0 end),0) as expenses, count(t) as transactionCount" + SUMMARY_FILTER)
    SummaryTotals summaryTotals(@Param("userId") Long userId, @Param("walletId") Long walletId, @Param("startDate") java.time.LocalDate startDate, @Param("endDate") java.time.LocalDate endDate, @Param("completed") Boolean completed);
    @Query("select c.id as categoryId, coalesce(c.name, 'Sem categoria') as categoryName, t.type as type, sum(t.amount) as total, count(t) as transactionCount" + SUMMARY_FILTER + " group by c.id, c.name, t.type order by sum(t.amount) desc")
    List<CategoryTotal> summaryCategories(@Param("userId") Long userId, @Param("walletId") Long walletId, @Param("startDate") java.time.LocalDate startDate, @Param("endDate") java.time.LocalDate endDate, @Param("completed") Boolean completed);
    @Query("select year(t.date) as yearValue, month(t.date) as monthValue, sum(case when t.type = com.ifpr.backend.model.TipoTransacao.RECEITA then t.amount else 0 end) as income, sum(case when t.type = com.ifpr.backend.model.TipoTransacao.DESPESA then t.amount else 0 end) as expense" + SUMMARY_FILTER + " group by year(t.date), month(t.date) order by year(t.date), month(t.date)")
    List<MonthTotal> summaryMonths(@Param("userId") Long userId, @Param("walletId") Long walletId, @Param("startDate") java.time.LocalDate startDate, @Param("endDate") java.time.LocalDate endDate, @Param("completed") Boolean completed);
    String FILTER = " from Transacao t where (t.wallet.owner.id = :userId or exists (select m.id from WalletMember m where m.wallet = t.wallet and m.user.id = :userId)) and (cast(:walletId as long) is null or t.wallet.id = :walletId) and (cast(:type as string) is null or t.type = :type) and (cast(:categoryId as long) is null or t.category.id = :categoryId) and (cast(:startDate as LocalDate) is null or t.date >= :startDate) and (cast(:endDate as LocalDate) is null or t.date <= :endDate) and (cast(:completed as boolean) is null or t.completed = :completed) and (:search = '' or locate(lower(:search), lower(t.description)) > 0)";
    @Query(value = "select t" + FILTER, countQuery = "select count(t)" + FILTER)
    org.springframework.data.domain.Page<Transacao> search(@Param("userId") Long userId, @Param("walletId") Long walletId, @Param("type") com.ifpr.backend.model.TipoTransacao type, @Param("categoryId") Long categoryId, @Param("startDate") java.time.LocalDate startDate, @Param("endDate") java.time.LocalDate endDate, @Param("completed") Boolean completed, @Param("search") String search, org.springframework.data.domain.Pageable pageable);
    interface Totals {
        java.math.BigDecimal getIncome();
        java.math.BigDecimal getExpenses();
    }
    @Query("select coalesce(sum(case when t.completed = true and t.type = com.ifpr.backend.model.TipoTransacao.RECEITA then t.amount else 0 end), 0) as income, coalesce(sum(case when t.completed = true and t.type = com.ifpr.backend.model.TipoTransacao.DESPESA then t.amount else 0 end), 0) as expenses" + FILTER)
    Totals totals(@Param("userId") Long userId, @Param("walletId") Long walletId, @Param("type") com.ifpr.backend.model.TipoTransacao type, @Param("categoryId") Long categoryId, @Param("startDate") java.time.LocalDate startDate, @Param("endDate") java.time.LocalDate endDate, @Param("completed") Boolean completed, @Param("search") String search);
    boolean existsByCategoryId(Long categoryId);
    @Query("select distinct t from Transacao t join fetch t.wallet w left join fetch t.category left join w.members m where w.owner.id = :userId or m.user.id = :userId order by t.date desc, t.id desc")
    List<Transacao> findAccessible(@Param("userId") Long userId);
}
