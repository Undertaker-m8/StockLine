package com.stockline.inventory.api;

import com.stockline.common.api.ApiException;
import com.stockline.common.api.PageResponse;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.service.InventoryService;
import com.stockline.inventory.service.MovementView;
import com.stockline.inventory.service.StockView;
import com.stockline.security.service.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api")
class InventoryController {

    private final InventoryService inventory;

    InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    record AdjustmentRequest(@NotNull Long locationId, @NotNull Long productId, @NotNull MovementType type,
                             @NotNull Long quantityDelta, @NotBlank @Size(max = 500) String reason) {
    }

    @GetMapping("/stock")
    PageResponse<StockView> stock(@AuthenticationPrincipal CurrentUser user,
                                  @RequestParam(required = false) Long locationId,
                                  @RequestParam(required = false) Long productId,
                                  @RequestParam(required = false) String search, Pageable pageable) {
        return PageResponse.of(inventory.stock(user, locationId, productId, search, false, unsorted(pageable)));
    }

    @GetMapping("/stock/low")
    PageResponse<StockView> lowStock(@AuthenticationPrincipal CurrentUser user,
                                     @RequestParam(required = false) Long locationId,
                                     @RequestParam(required = false) String search, Pageable pageable) {
        return PageResponse.of(inventory.stock(user, locationId, null, search, true, unsorted(pageable)));
    }

    /** A SELLER only sees their own location; a MANAGER needs this to ask another one for a part. */
    @GetMapping("/stock/availability")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    List<StockView> availability(@RequestParam List<Long> productId) {
        if (productId.size() > 200) {
            throw ApiException.rule("TOO_MANY_PRODUCTS", "200 produits au maximum");
        }
        return inventory.availability(productId);
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    PageResponse<MovementView> movements(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            Pageable pageable) {
        return PageResponse.of(inventory.movements(user, productId, locationId, from, to, unsorted(pageable)));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    void adjust(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody AdjustmentRequest r) {
        inventory.adjust(user, r.locationId(), r.productId(), r.type(), r.quantityDelta(), r.reason());
    }

    /** These lists have a fixed order: a "sort" parameter is ignored. */
    private static Pageable unsorted(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }
}
