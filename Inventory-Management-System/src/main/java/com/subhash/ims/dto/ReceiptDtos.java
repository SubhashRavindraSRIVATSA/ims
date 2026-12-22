package com.subhash.ims.dto;

import com.subhash.ims.entity.Units;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/** Request/response shapes for the "import a supermarket receipt" feature. */
public final class ReceiptDtos {
    private ReceiptDtos() {}

    /** One line read from the receipt, mapped (when possible) onto existing categories. */
    public record DraftItem(
            String name,
            BigDecimal quantity,
            Units unit,
            BigDecimal unitPrice,
            String categoryName,
            String parentCategoryName,
            boolean newCategory,
            String description) {}

    /** What the model read, for the user to review before anything is saved. */
    public record Draft(
            String supermarketName,
            Long supermarketId,
            List<DraftItem> items,
            List<String> warnings) {}

    public record ImportItem(
            @NotBlank @Size(max = 255) String name,
            @NotNull @DecimalMin("0.0") BigDecimal quantity,
            @NotNull Units unit,
            @NotNull @DecimalMin("0.0") BigDecimal unitPrice,
            @NotBlank @Size(max = 100) String categoryName,
            @Size(max = 100) String parentCategoryName,
            @Size(max = 255) String description) {}

    public record ImportRequest(
            @NotNull Long supermarketId,
            @NotEmpty @Valid List<ImportItem> items) {}

    public record ImportResult(
            int created,
            int updated,
            int categoriesCreated,
            List<String> createdCategories) {}
}
