package com.stockline.purchasing.api;

import com.stockline.common.api.ApiException;
import com.stockline.common.api.PageResponse;
import com.stockline.common.api.QuantityLine;
import com.stockline.purchasing.domain.PurchaseOrderLine;
import com.stockline.purchasing.domain.Supplier;
import com.stockline.purchasing.service.PurchaseOrderView;
import com.stockline.purchasing.service.PurchasingService;
import com.stockline.security.service.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
class PurchasingController {

    private final PurchasingService purchasing;

    PurchasingController(PurchasingService purchasing) {
        this.purchasing = purchasing;
    }

    record SupplierResponse(Long id, String name, String contact) {
        static SupplierResponse of(Supplier s) {
            return new SupplierResponse(s.getId(), s.getName(), s.getContact());
        }
    }

    record SupplierRequest(@NotBlank @Size(max = 200) String name, @Size(max = 500) String contact) {
    }

    record OrderLineRequest(@NotNull Long productId, @NotNull @Positive Long quantity,
                            @NotNull @PositiveOrZero Long unitCostMinor) {
    }

    record OrderRequest(@NotNull Long supplierId, @NotNull Long locationId,
                        @NotEmpty @Size(max = 200) List<@NotNull @Valid OrderLineRequest> lines) {
    }

    record ReceiveRequest(@NotEmpty @Size(max = 200) List<@NotNull @Valid QuantityLine> lines) {
    }

    @GetMapping("/suppliers")
    PageResponse<SupplierResponse> suppliers(@PageableDefault(size = 100, sort = "name") Pageable pageable) {
        return PageResponse.of(purchasing.suppliers(pageable).map(SupplierResponse::of));
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    SupplierResponse createSupplier(@Valid @RequestBody SupplierRequest r) {
        return SupplierResponse.of(purchasing.createSupplier(r.name(), r.contact()));
    }

    @GetMapping("/purchase-orders")
    PageResponse<PurchaseOrderView> list(@AuthenticationPrincipal CurrentUser user,
                                         @RequestParam(required = false) Long locationId,
                                         @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
                                         Pageable pageable) {
        return PageResponse.of(purchasing.list(user, locationId, pageable));
    }

    @PostMapping("/purchase-orders")
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseOrderView create(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody OrderRequest r) {
        Map<Long, PurchaseOrderLine> lines = new HashMap<>();
        for (OrderLineRequest line : r.lines()) {
            if (lines.put(line.productId(), new PurchaseOrderLine(line.quantity(), line.unitCostMinor())) != null) {
                throw ApiException.rule("DUPLICATE_PRODUCT", "Un produit apparaît deux fois");
            }
        }
        return purchasing.create(user, r.supplierId(), r.locationId(), lines);
    }

    @PostMapping("/purchase-orders/{id}/send")
    PurchaseOrderView send(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return purchasing.send(user, id);
    }

    @PostMapping("/purchase-orders/{id}/cancel")
    PurchaseOrderView cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return purchasing.cancel(user, id);
    }

    @PostMapping("/purchase-orders/{id}/receive")
    PurchaseOrderView receive(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                              @Valid @RequestBody ReceiveRequest r) {
        return purchasing.receive(user, id, QuantityLine.toPositiveMap(r.lines()));
    }
}
