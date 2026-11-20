package com.munaysukha.ventas.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "productos")
public class ProductoDoc {
    @Id
    private Long id;
    private String nombre;
    private String descripcion;
    private Double precio;

    @Transient
    private Integer stock;

    private String categoria;
    private String urlImagen;
    private boolean destacado;
    private Map<String, Object> especificaciones;
}
