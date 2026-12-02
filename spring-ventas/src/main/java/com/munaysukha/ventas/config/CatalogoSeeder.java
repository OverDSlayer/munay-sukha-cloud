package com.munaysukha.ventas.config;

import com.munaysukha.ventas.model.ProductoDoc;
import com.munaysukha.ventas.repository.ProductoRepository;
import com.munaysukha.ventas.service.StockRedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogoSeeder implements CommandLineRunner {

    private final ProductoRepository productoRepository;
    private final StockRedisService stockRedisService;

    @Override
    public void run(String... args) {
        if (productoRepository.count() == 0) {
            List<ProductoDoc> catalogoInicial = List.of(
                ProductoDoc.builder().id(1L).nombre("Mix Andino Energético Munay")
                    .descripcion("Quinua crocante, kiwicha pop, almendras y aguaymanto deshidratado.")
                    .precio(14.50).categoria("Snacks Saludables").urlImagen("assets/img/mix-andino.jpg").destacado(true)
                    .especificaciones(Map.of("pesoNeto", "150g", "caloriasPorcion", "180 kcal", "libreDeOctogonos", true)).build(),
                ProductoDoc.builder().id(2L).nombre("Chips de Camote Morado & Sal de Maras")
                    .descripcion("Hojuelas horneadas sin frituras con sal rosada de Maras.")
                    .precio(9.90).categoria("Snacks Saludables").urlImagen("assets/img/chips-camote.jpg").destacado(true)
                    .especificaciones(Map.of("pesoNeto", "100g", "sodio", "95mg", "vegano", true)).build(),
                ProductoDoc.builder().id(3L).nombre("Barras Proteicas de Cacao & Tarwi")
                    .descripcion("Pack x3 barras artesanales endulzadas con panela orgánica.")
                    .precio(18.00).categoria("Snacks Saludables").urlImagen("assets/img/barras-cacao-tarwi.jpg").destacado(false)
                    .especificaciones(Map.of("proteina", "12g por barra", "sinAzucarRefinada", true)).build(),
                ProductoDoc.builder().id(4L).nombre("Maceta Artesanal Inti Terracota")
                    .descripcion("Maceta de arcilla moldeada y pintada a mano con motivos andinos.")
                    .precio(38.00).categoria("Macetas Artesanales").urlImagen("assets/img/maceta-inti-terracota.jpg").destacado(true)
                    .especificaciones(Map.of("material", "Arcilla cocida", "dimensiones", "18x16cm", "edicionLimitada", true)).build(),
                ProductoDoc.builder().id(5L).nombre("Maceta Sukha Minimalista Cerámica")
                    .descripcion("Acabado mate blanco hueso ideal para suculentas de escritorio.")
                    .precio(29.50).categoria("Macetas Artesanales").urlImagen("assets/img/maceta-sukha-minimalista.jpg").destacado(true)
                    .especificaciones(Map.of("material", "Ceramica gres", "dimensiones", "12x12cm", "peso", "420g")).build()
            );
            productoRepository.saveAll(catalogoInicial);
        }
        for (long id = 1; id <= 5; id++) {
            if (stockRedisService.getStock(id) == 0) stockRedisService.setStock(id, 500);
        }
        log.info(">>> Catalogo MongoDB e inventario Redis listos.");
    }
}
