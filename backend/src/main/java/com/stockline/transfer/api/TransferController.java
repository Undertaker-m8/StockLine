package com.stockline.transfer.api;

import com.stockline.common.api.PageResponse;
import com.stockline.common.api.QuantityLine;
import com.stockline.security.service.CurrentUser;
import com.stockline.transfer.domain.TransferStatus;
import com.stockline.transfer.service.TransferService;
import com.stockline.transfer.service.TransferView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
class TransferController {

    private final TransferService transfers;

    TransferController(TransferService transfers) {
        this.transfers = transfers;
    }

    record CreateRequest(@NotNull Long fromLocationId, @NotNull Long toLocationId,
                         @NotEmpty @Size(max = 200) List<@NotNull @Valid QuantityLine> lines) {
    }

    record ShipRequest(@Size(max = 200) List<@NotNull @Valid QuantityLine> lines) {
    }

    record ReceiveRequest(@Size(max = 200) List<@NotNull @Valid QuantityLine> lines, @Size(max = 500) String note) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TransferView create(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody CreateRequest r) {
        return transfers.request(user, r.fromLocationId(), r.toLocationId(), QuantityLine.toPositiveMap(r.lines()));
    }

    @PatchMapping("/{id}/approve")
    TransferView approve(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return transfers.approve(user, id);
    }

    @PatchMapping("/{id}/reject")
    TransferView reject(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return transfers.reject(user, id);
    }

    @PatchMapping("/{id}/cancel")
    TransferView cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return transfers.cancel(user, id);
    }

    /** Without lines, everything requested is shipped. */
    @PatchMapping("/{id}/ship")
    TransferView ship(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                      @Valid @RequestBody(required = false) ShipRequest r) {
        return transfers.ship(user, id, QuantityLine.toMap(r == null ? null : r.lines()));
    }

    /** Without lines, everything shipped is received. */
    @PatchMapping("/{id}/receive")
    TransferView receive(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                         @Valid @RequestBody(required = false) ReceiveRequest r) {
        return transfers.receive(user, id, QuantityLine.toMap(r == null ? null : r.lines()),
                r == null ? null : r.note());
    }

    @GetMapping
    PageResponse<TransferView> list(@AuthenticationPrincipal CurrentUser user,
                                    @RequestParam(required = false) Long locationId,
                                    @RequestParam(required = false) TransferStatus status,
                                    @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
                                    Pageable pageable) {
        return PageResponse.of(transfers.list(user, locationId, status, pageable));
    }
}
