package com.munaysukha.ventas.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "pedidos")
public class PedidoDoc {
    @Id
    private String id;
    private Instant fechaCreacion;
    private String estado;
    private String direccionEnvio;
    private String ciudad;
    private Double total;
    private String odooSync;
    private List<Linea> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Linea {
        private Integer cantidad;
        private ProductoResumen producto;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductoResumen {
        private Long id;
        private String nombre;
        private Double precio;
    }
}
