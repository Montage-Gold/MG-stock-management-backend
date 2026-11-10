package com.montagegold.stock.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
public class StorageLocationResponse {

    private Long id;
    private String name;
    private boolean active;
    private LocalDateTime createdDate;
}
