package com.pratik.orderflow.catalog;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<Product> listProducts() {
        return productRepository.findAllByOrderBySkuAsc().stream()
                .map(ProductEntity::toDomain)
                .toList();
    }

    public Product requireProduct(String sku) {
        return productRepository.findBySku(sku)
                .map(ProductEntity::toDomain)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }
}
