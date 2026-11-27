package com.hiportafolio.service;

import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.NoSuchFileException;
import java.time.Duration;

final class SupabaseStorage {
    static final String PREFIJO_RUTA = "supabase:";

    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    void subir(String nombre, Part archivo) throws IOException {
        HttpRequest.Builder solicitud = solicitud("", nombre)
                .header("Content-Type", archivo.getContentType());
        try (InputStream contenido = archivo.getInputStream()) {
            enviar(solicitud.POST(HttpRequest.BodyPublishers.ofByteArray(contenido.readAllBytes())).build(),
                    HttpResponse.BodyHandlers.discarding());
        }
    }

    InputStream abrir(String nombre) throws IOException {
        return enviar(solicitud("authenticated/", nombre).GET().build(),
                HttpResponse.BodyHandlers.ofInputStream());
    }

    void eliminar(String nombre) throws IOException {
        try {
            enviar(solicitud("", nombre).DELETE().build(), HttpResponse.BodyHandlers.discarding());
        } catch (NoSuchFileException ignored) {
            // El archivo ya no existe.
        }
    }

    private HttpRequest.Builder solicitud(String acceso, String nombre) throws IOException {
        String clave = System.getenv("SUPABASE_SECRET_KEY");
        if (clave == null || !clave.startsWith("sb_secret_")) {
            throw new IOException("Configure SUPABASE_SECRET_KEY con la clave secreta del proyecto.");
        }

        String url = System.getenv("SUPABASE_URL");
        if (url == null || url.isBlank()) {
            url = "https://poyeusbmzlvbcuhfmfdy.supabase.co";
        }
        String bucket = System.getenv("SUPABASE_BUCKET");
        if (bucket == null || bucket.isBlank()) {
            bucket = System.getenv("SUPABASE_STORAGE_BUCKET");
        }
        if (bucket == null || bucket.isBlank()) {
            bucket = "Evidencias";
        }

        try {
            URI proyecto = URI.create(url.strip().replaceFirst("/+$", ""));
            if (!"https".equalsIgnoreCase(proyecto.getScheme()) || proyecto.getHost() == null
                    || proyecto.getUserInfo() != null || !proyecto.getRawPath().isEmpty()
                    || proyecto.getRawQuery() != null || proyecto.getRawFragment() != null
                    || !bucket.matches("[A-Za-z0-9_-]+") || !nombre.matches("[A-Za-z0-9_.-]+")) {
                throw new IOException("URL, bucket o nombre de archivo inválido para Supabase Storage.");
            }
            return HttpRequest.newBuilder(URI.create(proyecto + "/storage/v1/object/" + acceso + bucket + "/" + nombre))
                    .timeout(Duration.ofSeconds(60))
                    .header("apikey", clave);
        } catch (IllegalArgumentException e) {
            throw new IOException("Configuración inválida de Supabase Storage.");
        }
    }

    private <T> T enviar(HttpRequest solicitud, HttpResponse.BodyHandler<T> manejador) throws IOException {
        try {
            HttpResponse<T> respuesta = CLIENTE.send(solicitud, manejador);
            int estado = respuesta.statusCode();
            if (estado >= 200 && estado < 300) {
                return respuesta.body();
            }
            if (respuesta.body() instanceof InputStream contenido) {
                contenido.close();
            }
            if (estado == 404) {
                throw new NoSuchFileException(solicitud.uri().getPath());
            }
            throw new IOException("Supabase Storage respondió HTTP " + estado + " a " + solicitud.method());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpió la operación de Supabase Storage.", e);
        }
    }
}
