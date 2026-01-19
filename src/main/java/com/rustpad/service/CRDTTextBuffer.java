package com.rustpad.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.rustpad.model.CRDTCharacter;

/**
 * CRDTTextBuffer implements a sequence CRDT (RGA-style) for collaborative text
 * editing.
 *
 * Each character is represented as a CRDTCharacter node that references
 * the character that precedes it. Ordering is deterministic and merge-safe.
 */
@Component
public class CRDTTextBuffer {
    /**
     * Sentinel root node ID.
     * All first characters in the document reference this as their prevId.
     */
    private static final String HEAD_ID = "HEAD";

    /**
     * Index of all characters by ID for O(1) lookup.
     */
    private final Map<String, CRDTCharacter> indexById = new HashMap<>();

    /**
     * Adjacency list representing the CRDT tree.
     * Key -> parent character ID
     * Value -> ordered list of children inserted after that character
     */
    private final Map<String, List<CRDTCharacter>> children = new HashMap<>();

    /**
     * Monotonically increasing local counter used for ID generation.
     */
    private int localCounter = 0;

    /**
     * Globally unique replica ID.
     * Ensures character IDs are unique across replicas.
     */
    private final String replicaId = UUID.randomUUID().toString();

    /**
     * Initializes the CRDT with a HEAD sentinel node.
     */
    public CRDTTextBuffer() {
        indexById.put(HEAD_ID, new CRDTCharacter(HEAD_ID, null, '\0', true));
        children.put(HEAD_ID, new ArrayList<>());
    }

    /**
     * Inserts a new character after the given character ID.
     *
     * @param prevId ID of the character after which to insert
     * @param value  character to insert
     * @return the created CRDTCharacter
     */
    public synchronized CRDTCharacter insertAfter(String prevId, char value) {
        // Validate that the reference character exists
        if (!indexById.containsKey(prevId)) {
            throw new IllegalArgumentException("Unknown prevId: " + prevId);
        }

        // Generate a globally unique, totally ordered ID
        String id = replicaId + "-" + localCounter++;

        // Create CRDT character node
        CRDTCharacter c = new CRDTCharacter(id, prevId, value, false);

        // Register character globally
        indexById.put(id, c);

        // Attach character to its parent’s child list
        children.computeIfAbsent(prevId, k -> new ArrayList<>()).add(c);

        // Sort siblings deterministically to resolve concurrent inserts
        children.get(prevId).sort(Comparator.comparing(CRDTCharacter::getId));

        return c;
    }

    /**
     * Logically deletes a character by marking it as a tombstone.
     *
     * @param charId ID of the character to delete
     */
    public synchronized void delete(String charId) {
        CRDTCharacter c = indexById.get(charId);
        if (c != null) {
            c.setDeleted(true);
        }
    }

    /**
     * Merges a remote CRDT state into the local buffer.
     *
     * This operation is idempotent, commutative, and associative.
     *
     * @param remote list of CRDTCharacters from another replica
     */
    public synchronized void merge(List<CRDTCharacter> remote) {
        for (CRDTCharacter rc : remote) {
            indexById.putIfAbsent(
                    rc.getId(),
                    new CRDTCharacter(rc.getId(), rc.getPrevId(), rc.getValue(), rc.isDeleted()));

            children.putIfAbsent(rc.getPrevId(), new ArrayList<>());
        }

        for (CRDTCharacter rc : remote) {
            List<CRDTCharacter> list = children.get(rc.getPrevId());
            if (list.stream().noneMatch(c -> c.getId().equals(rc.getId()))) {
                list.add(indexById.get(rc.getId()));
                list.sort(Comparator.comparing(CRDTCharacter::getId));
            }

            CRDTCharacter local = indexById.get(rc.getPrevId());
            local.setDeleted(local.isDeleted() || rc.isDeleted());
        }
    }

    /**
     * Reconstructs the visible text by traversing the CRDT tree.
     *
     * @return rendered document text
     */
    public synchronized String getText() {
        StringBuilder sb = new StringBuilder();
        traverse(HEAD_ID, sb);
        return sb.toString();
    }

    /**
     * Depth-first traversal used to linearize the CRDT tree.
     *
     * @param id current character ID
     * @param sb output buffer
     */
    private void traverse(String id, StringBuilder sb) {
        for (CRDTCharacter c : children.getOrDefault(id, List.of())) {
            if (!c.isDeleted()) {
                sb.append(c.getValue());
            }
            traverse(c.getId(), sb);
        }
    }

    /**
     * Returns the full CRDT state, including tombstones.
     * Used for replication and merging.
     */
    public synchronized List<CRDTCharacter> getSequence() {
        return new ArrayList<>(indexById.values());
    }

    /**
     * Returns this replica's unique identifier.
     */
    public String getReplicaId() {
        return replicaId;
    }
}
