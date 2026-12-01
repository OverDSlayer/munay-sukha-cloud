package com.munaysukha.ventas.controller;

import com.munaysukha.ventas.dto.ItemRequest;
import com.munaysukha.ventas.dto.PedidoRequest;
import com.munaysukha.ventas.model.PedidoDoc;
import com.munaysukha.ventas.model.ProductoDoc;
import com.munaysukha.ventas.repository.PedidoRepository;
import com.munaysukha.ventas.repository.ProductoRepository;
import com.munaysukha.ventas.service.OdooXmlRpcService;
import com.munaysukha.ventas.service.StockRedisService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class VentasController {

    private final ProductoRepository productoRepository;
    private final PedidoRepository pedidoRepository;
    private final StockRedisService stockRedisService;
    private final OdooXmlRpcService odooXmlRpcService;
    private final MeterRegistry meterRegistry;

    private Counter ventasExitosasCounter;
    private Counter ventasRechazadasCounter;

    @PostConstruct
    public void initMetrics() {
        ventasExitosasCounter = Counter.builder("munay_ventas_exitosas_total")
                .description("Compras confirmadas con descuento atomico en Redis")
                .register(meterRegistry);
        ventasRechazadasCounter = Counter.builder("munay_ventas_rechazadas_stock_total")
                .description("Compras rechazadas por stock agotado")
                .register(meterRegistry);
    }

    @GetMapping("/api/productos")
    public List<ProductoDoc> listarProductos() {
        List<ProductoDoc> productos = productoRepository.findAll();
        productos.forEach(p -> p.setStock(stockRedisService.getStock(p.getId())));
        return productos;
    }

    @GetMapping("/api/productos/destacados")
    public List<ProductoDoc> listarDestacados() {
        List<ProductoDoc> destacados = productoRepository.findByDestacadoTrue();
        destacados.forEach(p -> p.setStock(stockRedisService.getStock(p.getId())));
        return destacados;
    }

    @PostMapping({"/api/pedidos/checkout", "/api/ventas/comprar"})
    public ResponseEntity<?> procesarCompra(@RequestBody PedidoRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El carrito esta vacio"));
        }

        List<ItemRequest> descontados = new ArrayList<>();
        for (ItemRequest item : request.getItems()) {
            int cant = (item.getCantidad() != null && item.getCantidad() > 0) ? item.getCantidad() : 1;
            if (!stockRedisService.descontarAtomico(item.getProductoId(), cant)) {
                descontados.forEach(d -> stockRedisService.devolverStock(d.getProductoId(), d.getCantidad()));
                ventasRechazadasCounter.increment();
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "estado", "SIN_STOCK",
                        "mensaje", "Stock agotado para producto ID " + item.getProductoId()
                ));
            }
            descontados.add(item);
        }

        String codigoQr = "QR-MUNAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        double total = request.getTotal() != null ? request.getTotal() : 0.0;
        String ciudad = request.getCiudad() != null ? request.getCiudad() : "Piura";

        String estadoOdoo = odooXmlRpcService.registrarOrdenEnOdoo(codigoQr, ciudad, total);
        ventasExitosasCounter.increment();

        // Persistimos el pedido en MongoDB para "Mis Pedidos" y para la analitica de Spark
        List<PedidoDoc.Linea> lineas = new ArrayList<>();
        for (ItemRequest item : request.getItems()) {
            int cant = (item.getCantidad() != null && item.getCantidad() > 0) ? item.getCantidad() : 1;
            ProductoDoc p = productoRepository.findById(item.getProductoId()).orElse(null);
            PedidoDoc.ProductoResumen resumen = new PedidoDoc.ProductoResumen(
                    item.getProductoId(),
                    p != null ? p.getNombre() : "Producto " + item.getProductoId(),
                    p != null ? p.getPrecio() : 0.0);
            lineas.add(new PedidoDoc.Linea(cant, resumen));
        }
        pedidoRepository.save(PedidoDoc.builder()
                .id(codigoQr)
                .fechaCreacion(Instant.now())
                .estado("PAGADO")
                .direccionEnvio(request.getDireccionEnvio())
                .ciudad(ciudad)
                .total(total)
                .odooSync(estadoOdoo)
                .items(lineas)
                .build());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("estado", "PAGADO_QR_SIMULADO");
        respuesta.put("codigoOperacion", codigoQr);
        respuesta.put("total", total);
        respuesta.put("odooSync", estadoOdoo);
        respuesta.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping({"/api/pedidos", "/api/pedidos/mis-pedidos"})
    public List<PedidoDoc> listarPedidos() {
        return pedidoRepository.findTop50ByOrderByFechaCreacionDesc();
    }

    @PutMapping("/api/pedidos/{id}/estado")
    public ResponseEntity<?> actualizarEstado(@PathVariable String id, @RequestParam String estado) {
        return pedidoRepository.findById(id)
                .map(p -> {
                    p.setEstado(estado);
                    return ResponseEntity.ok((Object) pedidoRepository.save(p));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/api/ventas/reset-stock")
    public ResponseEntity<?> resetStock(@RequestParam(defaultValue = "500") int cantidad) {
        for (long id = 1; id <= 5; id++) {
            stockRedisService.setStock(id, cantidad);
        }
        return ResponseEntity.ok(Map.of("mensaje", "Stock restablecido en Redis", "unidadesPorProducto", cantidad));
    }
}
