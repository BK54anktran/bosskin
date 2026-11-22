package com.bosskin.controller.payroll;

import com.bosskin.dto.payroll.PieceDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.payroll.PieceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * Lương theo sản phẩm (V68). Mọi API cần một trong PIECE_SELF / PIECE_VIEW / PIECE_MANAGE (PIECE_EDIT kéo theo PIECE_VIEW);
 * quyền chi tiết + phạm vi phòng ban do {@link PieceService} quyết định. Công ty tắt → 403 error.piece.disabled.
 */
@RestController
@RequestMapping("/api/v1/piece")
@RequiredArgsConstructor
public class PieceController {

    private final PieceService piece;

    @ModelAttribute
    void guard(@AuthenticationPrincipal User user) {
        if (user == null) return;
        piece.requireEnabled(user);
        if (!(user.hasPermission("PIECE_SELF") || user.hasPermission("PIECE_VIEW") || user.hasPermission("PIECE_MANAGE"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    @GetMapping("/products")
    public List<PieceDTO.ProductResponse> products(@AuthenticationPrincipal User user) {
        return piece.listProducts(user);
    }

    @PostMapping("/products")
    public PieceDTO.ProductResponse createProduct(@AuthenticationPrincipal User user, @Valid @RequestBody PieceDTO.ProductUpsert body) {
        return piece.createProduct(user, body);
    }

    @PutMapping("/products/{id}")
    public PieceDTO.ProductResponse updateProduct(@AuthenticationPrincipal User user, @PathVariable Long id,
                                                  @Valid @RequestBody PieceDTO.ProductUpsert body) {
        return piece.updateProduct(user, id, body);
    }

    @DeleteMapping("/products/{id}")
    public void deleteProduct(@AuthenticationPrincipal User user, @PathVariable Long id) {
        piece.deleteProduct(user, id);
    }

    @PostMapping("/products/{id}/prices")
    public PieceDTO.ProductResponse addPrice(@AuthenticationPrincipal User user, @PathVariable Long id,
                                             @Valid @RequestBody PieceDTO.PriceUpsert body) {
        return piece.addPrice(user, id, body);
    }

    @DeleteMapping("/products/{id}/prices/{priceId}")
    public PieceDTO.ProductResponse deletePrice(@AuthenticationPrincipal User user, @PathVariable Long id, @PathVariable Long priceId) {
        return piece.deletePrice(user, id, priceId);
    }

    @GetMapping("/employees")
    public List<PieceDTO.EmployeeOption> employees(@AuthenticationPrincipal User user) {
        return piece.employeeOptions(user);
    }

    @GetMapping("/entries")
    public PieceDTO.EntryPage entries(@AuthenticationPrincipal User user,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(required = false) Long employeeId,
                                      @RequestParam(required = false) Long departmentId,
                                      @RequestParam(required = false) Long productId,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size) {
        return piece.listEntries(user, from, to, employeeId, departmentId, productId, status, keyword, page, size);
    }

    @PostMapping("/entries")
    public PieceDTO.EntryResponse createEntry(@AuthenticationPrincipal User user, @Valid @RequestBody PieceDTO.EntryUpsert body) {
        return piece.createEntry(user, body);
    }

    @PutMapping("/entries/{id}")
    public PieceDTO.EntryResponse updateEntry(@AuthenticationPrincipal User user, @PathVariable Long id,
                                              @Valid @RequestBody PieceDTO.EntryUpsert body) {
        return piece.updateEntry(user, id, body);
    }

    @DeleteMapping("/entries/{id}")
    public void deleteEntry(@AuthenticationPrincipal User user, @PathVariable Long id) {
        piece.deleteEntry(user, id);
    }

    @PostMapping("/entries/{id}/approve")
    public PieceDTO.EntryResponse approve(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return piece.approve(user, id);
    }

    @PostMapping("/entries/{id}/reject")
    public PieceDTO.EntryResponse reject(@AuthenticationPrincipal User user, @PathVariable Long id,
                                         @RequestBody(required = false) PieceDTO.RejectRequest body) {
        return piece.reject(user, id, body == null ? null : body.getReason());
    }

    @PostMapping("/entries/approve-bulk")
    public PieceDTO.BulkApproveResult approveBulk(@AuthenticationPrincipal User user, @Valid @RequestBody PieceDTO.BulkApproveRequest body) {
        return piece.approveBulk(user, body);
    }
}
