package com.ifpr.backend.repository;

import java.util.List;
import com.ifpr.backend.model.Transacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransacaoRepository extends JpaRepository<Transacao, Long> {
    boolean existsByCategoryId(Long categoryId);
    @Query("select distinct t from Transacao t join fetch t.wallet w left join fetch t.category left join w.members m where w.owner.id = :userId or m.user.id = :userId order by t.date desc, t.id desc")
    List<Transacao> findAccessible(@Param("userId") Long userId);
}
