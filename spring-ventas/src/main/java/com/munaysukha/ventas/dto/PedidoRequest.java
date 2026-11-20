package com.munaysukha.ventas.dto;

import lombok.Data;
import java.util.List;

@Data
public class PedidoRequest {
    private String direccionEnvio;
    private String ciudad;
    private Double total;
    private List<ItemRequest> items;
}
