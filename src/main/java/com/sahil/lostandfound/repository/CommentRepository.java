package com.sahil.lostandfound.repository;

import com.sahil.lostandfound.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByItemIdOrderByIdAsc(Long itemId);
    List<Comment> findByUserEmailOrderByIdAsc(String userEmail);

    // Bulk fetch for many items at once (avoids N+1 queries in ItemController)
    List<Comment> findByItemIdInOrderByItemIdAscIdAsc(Collection<Long> itemIds);
}

