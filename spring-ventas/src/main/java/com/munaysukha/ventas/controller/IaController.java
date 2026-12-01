package com.munaysukha.ventas.controller;

import com.munaysukha.ventas.model.ProductoDoc;
import com.munaysukha.ventas.repository.ProductoRepository;
import com.munaysukha.ventas.service.IaRecomendadorService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class IaController {

    private final IaRecomendadorService iaService;
    private final ProductoRepository productoRepository;
    private final MeterRegistry meterRegistry;

    @PostMapping("/api/ia/recomendar")
    public Map<String, Object> recomendar(@RequestBody Map<String, Object> body) {
        String texto = String.valueOf(body.getOrDefault("texto", ""));
        List<ProductoDoc> catalogo = productoRepository.findAll();

        Map<String, Object> respuesta;
        if (iaService.configurado()) {
            try {
                respuesta = iaService.recomendarConGemini(texto, catalogo);
            } catch (Exception e) {
                log.warn("IA en Cloud Run no disponible, usando reglas locales: {}", e.getMessage());
                respuesta = iaService.recomendarLocal(texto, catalogo);
            }
        } else {
            respuesta = iaService.recomendarLocal(texto, catalogo);
        }

        meterRegistry.counter("munay_ia_recomendaciones_total", "fuente", String.valueOf(respuesta.get("fuente"))).increment();
        return respuesta;
    }
}
