package com.munaysukha.ventas.repository;

import com.munaysukha.ventas.model.PedidoDoc;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PedidoRepository extends MongoRepository<PedidoDoc, String> {
    List<PedidoDoc> findTop50ByOrderByFechaCreacionDesc();
}
