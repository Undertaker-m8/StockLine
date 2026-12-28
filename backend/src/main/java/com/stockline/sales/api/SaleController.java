package com.stockline.sales.api;

import com.stockline.common.api.PageResponse;
import com.stockline.sales.service.SaleService;
import com.stockline.sales.service.SaleView;
import com.stockline.security.service.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
class SaleController {

    private final SaleService sales;

    SaleController(SaleService sales) {
        this.sales = sales;
    }

    record LineRequest(@NotNull Long productId, @NotNull @Positive Long quantity) {
    }

    record SaleRequest(@NotNull Long locationId,
                       @NotEmpty @Size(max = 200) List<@NotNull @Valid LineRequest> lines) {
    }

    /** 201 for a new sale, 200 when the same request had already been recorded. */
    @PostMapping
    ResponseEntity<SaleView> record(@AuthenticationPrincipal CurrentUser user,
                                    @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key,
                                    @Valid @RequestBody SaleRequest request) {
        SaleService.Result result = sales.record(user, request.locationId(), key, request.lines().stream()
                .map(l -> new SaleService.Line(l.productId(), l.quantity())).toList());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.sale());
    }

    @GetMapping
    PageResponse<SaleView> list(@AuthenticationPrincipal CurrentUser user,
                                @RequestParam(required = false) Long locationId,
                                @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
                                Pageable pageable) {
        return PageResponse.of(sales.list(user, locationId, pageable));
    }
}
