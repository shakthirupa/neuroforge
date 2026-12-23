package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Role;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Role role) {}
