package com.neuroforge.nexus.dto;

public record LoginResponse(String token, UserProfileDto user) {}
