# CRDT Text Buffer Service Documentation

## Overview

This module implements a sequence CRDT (Conflict-Free Replicated Data Type) for collaborative text editing.
It allows multiple replicas to independently insert and delete characters and later merge their state without conflicts, guaranteeing eventual consistency.

The implementation is inspired by RGA (Replicated Growable Array)–style CRDTs.

Key properties:

- Insertions are ordered deterministically using unique character IDs

- Deletions are logical (tombstones)

- Merges are idempotent, commutative, and associative

- Text can be reconstructed deterministically from CRDT state

## Architecture
| Component        | Responsibility                          |
| ---------------- | --------------------------------------- |
| `CRDTTextBuffer` | Core CRDT logic and state               |
| `CRDTCharacter`  | Immutable CRDT element (character node) |
| `TextController` | REST API exposing CRDT operations       |

### CRDTCharacter
Represents a single character in the document.
| Field     | Description                                      |
| --------- | ------------------------------------------------ |
| `id`      | Globally unique identifier (`replicaId-counter`) |
| `prevId`  | ID of the character that precedes this one       |
| `value`   | Character value                                  |
| `deleted` | Tombstone flag                                   |

### Important:
Characters are never physically removed. Deletions are logical to preserve merge safety.

### Head Sentinel
A special root node:
```
HEAD
```
- ID: "HEAD"

- Not rendered

- All first characters reference HEAD as prevId
---
### CRDTTextBuffer
#### Internal State
```java
Map<String, CRDTCharacter> indexById
Map<String, List<CRDTCharacter>> children
```
| Structure   | Purpose                                      |
| ----------- | -------------------------------------------- |
| `indexById` | O(1) lookup by character ID                  |
| `children`  | Ordered adjacency list (tree representation) |

Characters are stored as a tree, then linearized via DFS traversal.

### ID Generation
Each replica generates IDs as:
```
<replicaId>-<localCounter>
```
This guarantees:

- Global uniqueness

- Deterministic ordering across replicas

## Operations
### Insert
```java
insertAfter(String prevId, char value)
```
#### Behavior

- Validates that prevId exists

- Creates a new CRDTCharacter

- Adds it to the children list of prevId

- Sorts siblings lexicographically by ID

#### Why sorting works

- Concurrent inserts after the same character are ordered deterministically

- No coordination required between replicas


### Delete
```java
delete(String charId)
```
#### Behavior

- Marks the character as deleted = true

- Character remains in the structure (tombstone)

#### Why tombstones

- Ensures merge safety

- Prevents resurrection of deleted characters

### Merge
```java
merge(List<CRDTCharacter> remote)
```
Merges a remote replica’s state into the local buffer.

#### Merge Algorithm

**Phase 1** – Register characters

Add missing characters to indexById

Initialize missing parent-child lists

**Phase 2** – Rebuild ordering

- Insert characters into their parent’s child list if absent

- Sort siblings deterministically

- Merge deletion flags using logical OR

#### CRDT Guarantees

- Idempotent: merging same state twice has no effect

- Commutative: merge(A, B) == merge(B, A)

- Associative: merge(merge(A, B), C) == merge(A, merge(B, C))

### Text Reconstruction
```java
getText()
```
Performs a depth-first traversal starting from HEAD:

1. Visit children in sorted order

2. Append character if not deleted

3. Recursively traverse descendants

This produces the canonical document text.


### Sequence Export
```java
getSequence()
```
Returns the entire CRDT state, including tombstones.

Used for:

- Replica synchronization

- Debugging

- Persistence


## REST API
### Base Path
```api
/api/text
```
#### Insert Character

**POST** `/insert`

**Request**
```json
{
  "prevId": "HEAD",
  "value": "H"
}
```
**Response**
```json
{
  "id": "replica-uuid-0",
  "prevId": "HEAD",
  "value": "H",
  "deleted": false
}
```
#### Delete Character
**POST** `/delete`
**Request**

```json
{
  "charId": "replica-uuid-0"
}
```

**Response**
```
200 OK
```
### Merge Remote State

**POST** `/merge`

**Request**

```json
[
  {
    "id": "remote-uuid-1",
    "prevId": "HEAD",
    "value": "A",
    "deleted": false
  }
]
```

**Response**
```
200 OK
```
### Get Full CRDT State

**GET** `/sequence`

Returns all characters, including deleted ones.

### Get Rendered Text
**GET** `/text`

### Get Replica ID

**GET** `/replicaId`

Returns the unique ID for this replica.

# Build command
Run this from the project root
```maven
mvn clean package
```