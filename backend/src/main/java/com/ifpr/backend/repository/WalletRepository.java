package com.ifpr.backend.repository;

import java.util.List;
import com.ifpr.backend.model.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletRepository extends JpaRepository<Wallet, Long> {
    @Query("select distinct w from Wallet w left join w.members m where w.owner.id = :userId or m.user.id = :userId order by w.name")
    List<Wallet> findAccessible(@Param("userId") Long userId);
}
