package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Role;
import jakarta.validation.constraints.NotNull;

public record RoleChangeRequest(@NotNull Role role, String reason) {}
