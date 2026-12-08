package com.musiccollection.manager.dto;

import com.musiccollection.manager.model.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class JournalInput {
    public record Rating(@NotNull ScoreType type, BigDecimal value, BigDecimal previous,
            @Size(max=1000) String reason) {}
    public record Review(@Size(max=30000) String text) {}
    public record Note(@NotNull @PastOrPresent LocalDate date, @NotBlank @Size(max=12000) String text) {}
    public record Favorite(@NotNull Boolean value) {}
    public record Status(@NotNull ListeningStatus value) {}
    public record Finish(@PastOrPresent LocalDate date) {}
    public record Copy(@NotNull UUID sourceId) {}
}
