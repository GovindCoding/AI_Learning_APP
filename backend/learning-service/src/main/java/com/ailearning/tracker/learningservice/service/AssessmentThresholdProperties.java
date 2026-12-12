package com.ailearning.tracker.learningservice.service;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.assessment.thresholds")
@Getter
@Setter
public class AssessmentThresholdProperties {
    private int strongMin = 85;
    private int goodMin = 70;
    private int partialMin = 50;
}
