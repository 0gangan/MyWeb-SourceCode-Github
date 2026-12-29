package com.ganxiangqi.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiInfoVO {
    private boolean llmAvailable;
    private boolean llmEnabled;
    private String mode;
    private String provider;
    private String model;
    private String message;
    private List<AiLevelVO> levels;
}
