package ru.mirea.avia.controller;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.avia.dto.*;
import ru.mirea.avia.error.BadRequestException;
import ru.mirea.avia.service.BookingManagementService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bookings/management")
public class BookingManagementController {
    private final BookingManagementService service;
    public BookingManagementController(BookingManagementService service) { this.service = service; }

    @GetMapping public List<BookingManagementRow> list() { return service.list(); }
    @PostMapping("/bulk-update") public Map<String,Integer> bulkUpdate(@Valid @RequestBody BookingBulkUpdateRequest request) {
        return Map.of("updated", service.updateSelected(request));
    }
    @GetMapping("/csv") public BookingCsvExportResponse exportCsv() { return service.exportCsv(); }
    @PostMapping(value = "/csv/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
    public BookingCsvPreviewResponse previewCsv(@Valid @RequestBody BookingCsvRequest request) {
        return service.previewCsv(request.csv());
    }
    @PostMapping(value = "/csv/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BookingCsvPreviewResponse previewCsvFile(@RequestParam("file") MultipartFile file) {
        return service.previewCsv(readCsv(file));
    }
    @PostMapping(value = "/csv/apply", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String,Integer> applyCsv(@Valid @RequestBody BookingCsvRequest request) {
        return Map.of("updated", service.applyCsv(request.csv()));
    }
    @PostMapping(value = "/csv/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,Integer> applyCsvFile(@RequestParam("file") MultipartFile file) {
        return Map.of("updated", service.applyCsv(readCsv(file)));
    }

    private static String readCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Файл CSV пуст");
        }
        try {
            String text = new String(file.getBytes(), StandardCharsets.UTF_8);
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (IOException e) {
            throw new BadRequestException("Не удалось прочитать CSV-файл");
        }
    }
}
