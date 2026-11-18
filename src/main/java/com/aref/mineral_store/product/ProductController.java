
package com.aref.mineral_store.product;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final List<Product> products = new ArrayList<>();

    public ProductController() {
        Product quartz = new Product();
        quartz.setId(1L);
        quartz.setName("Quartz Crystal");
        quartz.setPrice(new BigDecimal("45.00"));
        quartz.setCategory(ProductCategory.MINERAL);
        quartz.setDescription("Natural quartz crystal specimen");

        Product sapphire = new Product();
        sapphire.setId(2L);
        sapphire.setName("Blue Sapphire");
        sapphire.setPrice(new BigDecimal("350.00"));
        sapphire.setCategory(ProductCategory.GEMSTONE);
        sapphire.setDescription("Natural blue sapphire gemstone");

        Product ring = new Product();
        ring.setId(3L);
        ring.setName("Silver Sapphire Ring");
        ring.setPrice(new BigDecimal("220.00"));
        ring.setCategory(ProductCategory.JEWELRY);
        ring.setDescription("Handcrafted silver ring with sapphire");

        products.add(quartz);
        products.add(sapphire);
        products.add(ring);
    }

    @GetMapping
    public List<Product> getAllProducts() {
        return products;
    }

    @GetMapping("/1")
    public String getName() {
        return "AREF";
    }
}

