package com.munaysukha.ventas.repository;

import com.munaysukha.ventas.model.ProductoDoc;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface ProductoRepository extends MongoRepository<ProductoDoc, Long> {
    List<ProductoDoc> findByDestacadoTrue();
}
