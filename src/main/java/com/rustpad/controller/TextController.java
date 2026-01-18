package com.rustpad.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rustpad.dto.DeleteRequest;
import com.rustpad.dto.InsertRequest;
import com.rustpad.model.CRDTCharacter;
import com.rustpad.service.CRDTTextBuffer;

import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/text")
@RequiredArgsConstructor
public class TextController {
    private final CRDTTextBuffer buffer;

    @PostMapping("/insert")
    public ResponseEntity<CRDTCharacter> insert(@RequestBody InsertRequest request) {
        CRDTCharacter inserted = buffer.insertAfter(request.getPrevId(), request.getValue());
        return ResponseEntity.ok(inserted);
    }

    @PostMapping("/delete")
    public ResponseEntity<Void> delete(@RequestBody DeleteRequest request) {
        buffer.delete(request.getCharId());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/merge")
    public ResponseEntity<Void> merge(@RequestBody List<CRDTCharacter> remoteBuffer) {
        buffer.merge(remoteBuffer);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/text")
    public ResponseEntity<List<CRDTCharacter>> getText() {
        return ResponseEntity.ok(buffer.getSequence());
    }

    @GetMapping("/sequence")
    public ResponseEntity<List<CRDTCharacter>> getSequence() {
        return ResponseEntity.ok(buffer.getSequence());
    }

    @GetMapping("/replicaId")
    public ResponseEntity<String> getReplicaId() {
        return ResponseEntity.ok(buffer.getReplicaId());
    }
}