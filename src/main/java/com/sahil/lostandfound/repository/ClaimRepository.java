package com.sahil.lostandfound.repository;

import com.sahil.lostandfound.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findByItemIdOrderByIdDesc(Long itemId);
    List<Claim> findByUserEmailOrderByIdDesc(String userEmail);

    // Bulk fetch for many items at once (avoids N+1 queries in ItemController)
    List<Claim> findByItemIdInOrderByItemIdAscIdDesc(Collection<Long> itemIds);
}

