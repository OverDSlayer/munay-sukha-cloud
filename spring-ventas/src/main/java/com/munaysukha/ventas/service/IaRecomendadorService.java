package com.munaysukha.ventas.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.munaysukha.ventas.model.ProductoDoc;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Cliente del microservicio "ia-recomendador" desplegado en Cloud Run (Gemini en Vertex AI).
 *
 * Seguridad: el servicio de Cloud Run NO es publico. Desde GKE obtenemos un ID token
 * del metadata server (Workload Identity -> cuenta de servicio de Google con rol
 * roles/run.invoker) y lo enviamos como Bearer token.
 *
 * Si la IA no esta configurada o falla, devolvemos una recomendacion local por reglas
 * para que la tienda nunca se rompa durante la demo.
 */
@Slf4j
@Service
public class IaRecomendadorService {

    private static final String METADATA_IDENTITY_URL =
            "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=";

    @Value("${ia.service-url:}")
    private String iaServiceUrl;

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public boolean configurado() {
        return iaServiceUrl != null && !iaServiceUrl.isBlank();
    }

    /** Llama a Cloud Run. Lanza excepcion si algo falla (el controlador decide el fallback). */
    public Map<String, Object> recomendarConGemini(String texto, List<ProductoDoc> catalogo) throws Exception {
        String base = iaServiceUrl.endsWith("/") ? iaServiceUrl.substring(0, iaServiceUrl.length() - 1) : iaServiceUrl;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("texto", texto);
        body.put("catalogo", catalogo.stream().map(p -> Map.of(
                "nombre", p.getNombre(),
                "categoria", Objects.toString(p.getCategoria(), ""),
                "descripcion", Objects.toString(p.getDescripcion(), ""),
                "precio", p.getPrecio() != null ? p.getPrecio() : 0.0
        )).toList());

        HttpRequest.Builder req = HttpRequest.newBuilder()
                .uri(URI.create(base + "/recomendar"))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));

        String token = obtenerIdToken(base);
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }

        HttpResponse<String> resp = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IllegalStateException("Cloud Run respondio HTTP " + resp.statusCode());
        }
        JsonNode json = mapper.readTree(resp.body());
        List<String> nombres = new ArrayList<>();
        json.path("nombresProductosIA").forEach(n -> nombres.add(n.asText()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mensaje", json.path("mensaje").asText());
        out.put("nombresProductosIA", nombres);
        out.put("fuente", "gemini-cloud-run");
        out.put("modelo", json.path("modelo").asText(""));
        return out;
    }

    /** ID token firmado por Google para invocar Cloud Run (solo funciona dentro de GCP). */
    private String obtenerIdToken(String audience) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(METADATA_IDENTITY_URL + URLEncoder.encode(audience, StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(2))
                    .header("Metadata-Flavor", "Google")
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() == 200 ? resp.body().trim() : null;
        } catch (Exception e) {
            log.debug("Sin metadata server (entorno local): {}", e.getMessage());
            return null;
        }
    }

    /** Plan B sin IA: elige productos segun el estado de IMC mencionado en el texto. */
    public Map<String, Object> recomendarLocal(String texto, List<ProductoDoc> catalogo) {
        String t = texto == null ? "" : texto.toLowerCase();
        List<ProductoDoc> snacks = catalogo.stream()
                .filter(p -> Objects.toString(p.getCategoria(), "").toLowerCase().contains("snack"))
                .toList();
        List<ProductoDoc> base = snacks.isEmpty() ? catalogo : snacks;

        String mensaje;
        Comparator<ProductoDoc> orden;
        if (t.contains("bajo peso")) {
            mensaje = "Tu cuerpo necesita energia de calidad: suma snacks andinos nutritivos entre comidas.";
            orden = Comparator.comparing((ProductoDoc p) -> p.getPrecio() == null ? 0 : p.getPrecio()).reversed();
        } else if (t.contains("sobrepeso") || t.contains("obesidad")) {
            mensaje = "Cada pequeño cambio cuenta: elige snacks ligeros, horneados y sin azucar refinada.";
            orden = Comparator.comparing((ProductoDoc p) -> p.getPrecio() == null ? 0 : p.getPrecio());
        } else {
            mensaje = "¡Vas muy bien! Mantén el equilibrio con opciones naturales y un toque verde en casa.";
            orden = Comparator.comparing(ProductoDoc::getId);
        }
        List<String> nombres = new ArrayList<>(base.stream().sorted(orden).limit(2).map(ProductoDoc::getNombre).toList());
        catalogo.stream()
                .filter(p -> !nombres.contains(p.getNombre()) && Objects.toString(p.getCategoria(), "").toLowerCase().contains("maceta"))
                .findFirst().ifPresent(p -> nombres.add(p.getNombre()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mensaje", mensaje);
        out.put("nombresProductosIA", nombres);
        out.put("fuente", "reglas-locales");
        return out;
    }
}
