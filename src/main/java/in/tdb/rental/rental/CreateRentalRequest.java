package in.tdb.rental.rental;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateRentalRequest(
        @NotBlank @Size(max = 100) String customerName,
        @NotNull @Pattern(regexp = "[6-9]\\d{9}", message = "must be a 10-digit Indian mobile number") String customerPhone,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid Item> items) {

    public record Item(
            @NotNull Long equipmentId,
            @NotNull @Positive @Max(1000) Integer quantity) {
    }
}
