package com.subhash.ims.service.impl;

import com.subhash.ims.dto.ReceiptDtos.DraftItem;
import com.subhash.ims.entity.Product;
import com.subhash.ims.entity.Supermarket;
import com.subhash.ims.entity.Units;
import com.subhash.ims.repository.CategoryRepository;
import com.subhash.ims.repository.ProductRepository;
import com.subhash.ims.repository.SupermarketRepository;
import com.subhash.ims.service.StockService;
import com.subhash.ims.service.receipt.CategoryGuesser;
import com.subhash.ims.service.receipt.ReceiptParser;
import com.subhash.ims.service.receipt.ReceiptTextExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** The units a draft proposes for packs whose name gives a weight. */
class ReceiptServiceImplTest {

    private DraftItem analyzeButter(Product... stocked) {
        SupermarketRepository shops = mock(SupermarketRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        ReceiptTextExtractor extractor = mock(ReceiptTextExtractor.class);
        when(shops.findAllByOrderByNameAsc()).thenReturn(List.of(new Supermarket(1L, "Leclerc")));
        when(products.findBySupermarketId(1L)).thenReturn(List.of(stocked));
        when(extractor.fromPdf(any())).thenReturn("""
                E.LECLERC
                TTC TVA
                BEURRE DOUX 250G 2.75 1
                Total 1 articles 2.75
                """);
        ReceiptServiceImpl service = new ReceiptServiceImpl(mock(CategoryRepository.class), shops,
                new StockService(products), products, extractor, new ReceiptParser(), new CategoryGuesser());
        return service.analyze(new MockMultipartFile("file", "r.pdf", "application/pdf", new byte[]{1})).items().get(0);
    }

    @Test
    void proposesKilogramsForANewProduct() {
        DraftItem item = analyzeButter();
        assertEquals(Units.KILOGRAMS, item.unit());
        assertEquals("0.250", item.quantity().toPlainString());
        assertEquals("11.000", item.unitPrice().toPlainString());
    }

    @Test
    void staysInPiecesWhenAlreadyStockedInPieces() {
        DraftItem item = analyzeButter(Product.builder().id(5L).name("Beurre doux 250g").unit(Units.UNITS).build());
        assertEquals(Units.UNITS, item.unit());
        assertEquals("1.000", item.quantity().toPlainString());
        assertEquals("2.750", item.unitPrice().toPlainString());
    }
}
