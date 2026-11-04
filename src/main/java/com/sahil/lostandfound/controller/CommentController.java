package com.sahil.lostandfound.controller;

import com.sahil.lostandfound.config.AuthGuard;
import com.sahil.lostandfound.entity.Comment;
import com.sahil.lostandfound.repository.CommentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@CrossOrigin(origins = "*")
public class CommentController {

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private AuthGuard authGuard;

    @GetMapping("/item/{itemId}")
    public List<Comment> getCommentsByItem(@PathVariable Long itemId) {
        return commentRepository.findByItemIdOrderByIdAsc(itemId);
    }

    @GetMapping("/user/{email}")
    public List<Comment> getCommentsByUserEmail(@PathVariable String email) {
        return commentRepository.findByUserEmailOrderByIdAsc(email);
    }

    @PostMapping
    public ResponseEntity<Comment> addComment(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                              @RequestBody Comment comment) {
        String actorEmail = authGuard.requireEmail(authHeader);
        // Stamp the commenter's email so deletion is enforceable server-side
        if (comment.getUserEmail() == null || comment.getUserEmail().isBlank()) {
            comment.setUserEmail(actorEmail);
        }
        if (comment.getTime() == null || comment.getTime().isBlank()) {
            comment.setTime("Just now");
        }
        Comment savedComment = commentRepository.save(comment);
        return ResponseEntity.ok(savedComment);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteComment(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                              @PathVariable Long id) {
        String actorEmail = authGuard.requireEmail(authHeader);
        return commentRepository.findById(id).map(existing -> {
            authGuard.requireOwnershipOrSuperAdmin(actorEmail, existing.getUserEmail(), "delete");
            commentRepository.delete(existing);
            return ResponseEntity.noContent().<Void>build();
        }).orElse(ResponseEntity.notFound().build());
    }
}

