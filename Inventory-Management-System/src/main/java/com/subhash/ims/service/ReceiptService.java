package com.subhash.ims.service;

import com.subhash.ims.dto.ReceiptDtos.Draft;
import com.subhash.ims.dto.ReceiptDtos.ImportRequest;
import com.subhash.ims.dto.ReceiptDtos.ImportResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * Turns a supermarket receipt (PDF or image) into products and categories.
 * Two steps: {@link #analyze} produces a draft for review, {@link #importItems} saves the confirmed draft.
 */
public interface ReceiptService {

    /** Reads the receipt and returns what was found; nothing is saved. */
    Draft analyze(MultipartFile file);

    /** Creates missing (sub-)categories and adds or tops up products from the reviewed items. */
    ImportResult importItems(ImportRequest request);
}
