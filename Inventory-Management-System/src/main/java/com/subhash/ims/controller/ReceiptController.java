package com.subhash.ims.controller;

import com.subhash.ims.dto.ReceiptDtos.*;
import com.subhash.ims.service.ReceiptService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/receipts")
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptService receiptService;

    /** Reads the uploaded receipt and returns a draft for review; nothing is saved yet. */
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Draft analyze(@RequestParam("file") MultipartFile file) {
        return receiptService.analyze(file);
    }

    /** Saves the reviewed items: creates missing (sub-)categories and adds or tops up products. */
    @PostMapping("/import")
    public ImportResult importItems(@Valid @RequestBody ImportRequest request) {
        return receiptService.importItems(request);
    }
}
