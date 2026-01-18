package com.rustpad.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CRDTCharacter {
    private String id;
    private String prevId;
    private char value;
    private boolean deleted = false;
}
