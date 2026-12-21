package com.smartsplit.web;

import com.smartsplit.dto.expense.CreateExpenseRequest;
import com.smartsplit.dto.expense.ExpenseResponse;
import com.smartsplit.service.CsvExportService;
import com.smartsplit.service.ExpenseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
@Tag(name = "Expenses")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final CsvExportService csvExportService;

    public ExpenseController(ExpenseService expenseService, CsvExportService csvExportService) {
        this.expenseService = expenseService;
        this.csvExportService = csvExportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an expense and persist its splits in one transaction")
    public ExpenseResponse create(@PathVariable Long groupId, @Valid @RequestBody CreateExpenseRequest request) {
        return expenseService.create(groupId, request);
    }

    @GetMapping
    @Operation(summary = "List expenses in a group")
    public List<ExpenseResponse> list(@PathVariable Long groupId) {
        return expenseService.list(groupId);
    }

    @GetMapping("/export.csv")
    @Operation(summary = "Export group expenses as RFC 4180 CSV")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long groupId) {
        String csv = csvExportService.exportGroupExpenses(groupId);
        byte[] body = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"group-" + groupId + "-expenses.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/{expenseId}")
    @Operation(summary = "Inspect a single expense and its splits")
    public ExpenseResponse get(@PathVariable Long groupId, @PathVariable Long expenseId) {
        return expenseService.get(groupId, expenseId);
    }

    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an expense and its splits")
    public void delete(@PathVariable Long groupId, @PathVariable Long expenseId) {
        expenseService.delete(groupId, expenseId);
    }
}
