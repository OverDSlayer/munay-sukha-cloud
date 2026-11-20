package com.munaysukha.ventas.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class OdooXmlRpcService {

    @Value("${odoo.enabled}")
    private boolean enabled;

    @Value("${odoo.url}")
    private String odooUrl;

    @Value("${odoo.db}")
    private String db;

    @Value("${odoo.username}")
    private String username;

    @Value("${odoo.password}")
    private String password;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    public String registrarOrdenEnOdoo(String codigoQr, String ciudad, double total) {
        if (!enabled) {
            return "ODOO_STANDBY";
        }
        try {
            int uid = autenticar();
            if (uid <= 0) return "ODOO_AUTH_ERROR";

            String createXml = String.format("""
                <?xml version="1.0"?>
                <methodCall>
                  <methodName>execute_kw</methodName>
                  <params>
                    <param><value><string>%s</string></value></param>
                    <param><value><int>%d</int></value></param>
                    <param><value><string>%s</string></value></param>
                    <param><value><string>sale.order</string></value></param>
                    <param><value><string>create</string></value></param>
                    <param><value><array><data>
                      <value><struct>
                        <member><name>partner_id</name><value><int>1</int></value></member>
                        <member><name>client_order_ref</name><value><string>%s - %s (S/ %.2f)</string></value></member>
                      </struct></value>
                    </data></array></value></param>
                  </params>
                </methodCall>
                """, db, uid, password, codigoQr, ciudad, total);

            String resp = postXml(odooUrl + "/xmlrpc/2/object", createXml);
            return "ODOO_SYNC_OK: " + extraerInt(resp);
        } catch (Exception e) {
            log.warn("No se pudo sincronizar con Odoo: {}", e.getMessage());
            return "ODOO_DEGRADED_FALLBACK";
        }
    }

    private int autenticar() throws Exception {
        String authXml = String.format("""
            <?xml version="1.0"?>
            <methodCall>
              <methodName>authenticate</methodName>
              <params>
                <param><value><string>%s</string></value></param>
                <param><value><string>%s</string></value></param>
                <param><value><string>%s</string></value></param>
                <param><value><struct/></value></param>
              </params>
            </methodCall>
            """, db, username, password);
        return extraerInt(postXml(odooUrl + "/xmlrpc/2/common", authXml));
    }

    private String postXml(String endpoint, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(2))
                .header("Content-Type", "text/xml")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private int extraerInt(String xml) {
        Matcher m = Pattern.compile("<int>(\\d+)</int>").matcher(xml);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }
}
