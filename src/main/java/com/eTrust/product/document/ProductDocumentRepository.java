package com.eTrust.product.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductDocumentRepository extends JpaRepository<ProductDocumentEntity, Long> {

    List<ProductDocumentEntity> findByProductIdOrderById(Long productId);

    Optional<ProductDocumentEntity> findFirstByProductIdAndTypeOrderByIdDesc(Long productId, String type);
}
