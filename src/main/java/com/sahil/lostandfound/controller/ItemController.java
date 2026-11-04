package com.sahil.lostandfound.controller;

import com.sahil.lostandfound.config.AuthGuard;
import com.sahil.lostandfound.entity.Claim;
import com.sahil.lostandfound.entity.Comment;
import com.sahil.lostandfound.entity.Item;
import com.sahil.lostandfound.repository.ClaimRepository;
import com.sahil.lostandfound.repository.CommentRepository;
import com.sahil.lostandfound.repository.ItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/items")
@CrossOrigin(origins = "*")
public class ItemController {

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private AuthGuard authGuard;

    @GetMapping
    public List<Item> getAllItems() {
        List<Item> items = itemRepository.findAllByOrderByIdDesc();
        attachRelations(items);
        return items;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Item> getItemById(@PathVariable Long id) {
        return itemRepository.findById(id).map(item -> {
            attachRelations(List.of(item));
            return ResponseEntity.ok(item);
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{email}")
    public List<Item> getItemsByFinderEmail(@PathVariable String email) {
        List<Item> items = itemRepository.findByFinderEmailOrderByIdDesc(email);
        attachRelations(items);
        return items;
    }

    // Loads all claims & comments for the given items with only 2 bulk queries
    // instead of 2 queries per item (N+1 problem). O(1) queries regardless of feed size.
    private void attachRelations(List<Item> items) {
        if (items.isEmpty()) return;

        List<Long> itemIds = items.stream().map(Item::getId).toList();

        Map<Long, List<Claim>> claimsByItemId = new HashMap<>();
        for (Claim claim : claimRepository.findByItemIdInOrderByItemIdAscIdDesc(itemIds)) {
            claimsByItemId.computeIfAbsent(claim.getItemId(), k -> new ArrayList<>()).add(claim);
        }

        Map<Long, List<Comment>> commentsByItemId = new HashMap<>();
        for (Comment comment : commentRepository.findByItemIdInOrderByItemIdAscIdAsc(itemIds)) {
            commentsByItemId.computeIfAbsent(comment.getItemId(), k -> new ArrayList<>()).add(comment);
        }

        for (Item item : items) {
            item.setClaims(claimsByItemId.getOrDefault(item.getId(), new ArrayList<>()));
            item.setComments(commentsByItemId.getOrDefault(item.getId(), new ArrayList<>()));
        }
    }

    @PostMapping
    public ResponseEntity<Item> createFoundItem(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                                @RequestBody Item item) {
        String actorEmail = authGuard.requireEmail(authHeader);
        // Stamp the reporter's email so ownership can be enforced server-side later
        if (item.getFinderEmail() == null || item.getFinderEmail().isBlank()) {
            item.setFinderEmail(actorEmail);
        }
        item.setType("FOUND");
        if (item.getTimeAgo() == null || item.getTimeAgo().isBlank()) {
            item.setTimeAgo("Just now");
        }
        if (item.getImage() == null || item.getImage().isBlank()) {
            item.setImage("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 400 300'><rect width='400' height='300' fill='%23f1eadb'/><rect x='40' y='40' width='320' height='220' rx='16' fill='%23faf5e9' stroke='%2317120d' stroke-width='4'/><path d='M100 180 L160 120 L220 170 L280 110 L340 180 Z' fill='%23574b3c'/><circle cx='130' cy='90' r='25' fill='%23f1eadb'/></svg>");
        }
        Item savedItem = itemRepository.save(item);
        return ResponseEntity.ok(savedItem);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Item> updateItem(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                           @PathVariable Long id,
                                           @RequestBody Item updatedItem) {
        String actorEmail = authGuard.requireEmail(authHeader);
        return itemRepository.findById(id).map(existing -> {
            authGuard.requireOwnership(actorEmail, existing.getFinderEmail(), "edit");
            existing.setTitle(updatedItem.getTitle());
            existing.setDescription(updatedItem.getDescription());
            existing.setLocation(updatedItem.getLocation());
            if (updatedItem.getImage() != null && !updatedItem.getImage().isBlank()) {
                existing.setImage(updatedItem.getImage());
            }
            Item saved = itemRepository.save(existing);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteItem(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                           @PathVariable Long id) {
        String actorEmail = authGuard.requireEmail(authHeader);
        return itemRepository.findById(id).map(existing -> {
            authGuard.requireOwnershipOrSuperAdmin(actorEmail, existing.getFinderEmail(), "delete");
            itemRepository.delete(existing);
            return ResponseEntity.noContent().<Void>build();
        }).orElse(ResponseEntity.notFound().build());
    }
}
