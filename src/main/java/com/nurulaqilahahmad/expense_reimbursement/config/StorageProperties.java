package com.nurulaqilahahmad.expense_reimbursement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.storage")
public record StorageProperties(String bucket, String region, String endpoint, Duration viewUrlTtl) {}
