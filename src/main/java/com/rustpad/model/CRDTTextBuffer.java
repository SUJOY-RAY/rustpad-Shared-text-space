package com.rustpad.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import lombok.val;

@Component
public class CRDTTextBuffer {

    private static final String HEAD_ID = "HEAD";

    private final Map<String, CRDTCharacter> indexById = new HashMap<>();
    private final Map<String, List<CRDTCharacter>> children = new HashMap<>();

    private int localCounter = 0;

    private final String replicaId = UUID.randomUUID().toString();

    public CRDTTextBuffer() {
        indexById.put(HEAD_ID, new CRDTCharacter(HEAD_ID, null, '\0', true));
        children.put(HEAD_ID, new ArrayList<>());
    }

    public synchronized CRDTCharacter insertAfter(String prevId, char value) {
        if (!indexById.containsKey(prevId)) {
            throw new IllegalArgumentException("Unknown prevId: " + prevId);
        }
        String id = replicaId + "-" + localCounter++;

        CRDTCharacter c = new CRDTCharacter(id, prevId, value, false);

        indexById.put(id, c);
        children.computeIfAbsent(prevId, k -> new ArrayList<>()).add(c);
        children.get(prevId).sort(Comparator.comparing(CRDTCharacter::getId));

        return c;
    }

    public synchronized void delete(String charId) {
        CRDTCharacter c = indexById.get(charId);
        if (c != null) {
            c.setDeleted(true);
        }
    }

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

    public synchronized String getText() {
        StringBuilder sb = new StringBuilder();
        traverse(HEAD_ID, sb);
        return sb.toString();
    }

    private void traverse(String id, StringBuilder sb) {
        for (CRDTCharacter c : children.getOrDefault(id, List.of())) {
            if (!c.isDeleted()) {
                sb.append(c.getValue());
            }
            traverse(c.getId(), sb);
        }
    }

    public synchronized List<CRDTCharacter> getSequence() {
        return new ArrayList<>(indexById.values());
    }

    public String getReplicaId() {
        return replicaId;
    }

}
