package com.hiportafolio.controller;

import com.hiportafolio.exception.ApplicationException;
import com.hiportafolio.model.Archivo;
import com.hiportafolio.service.ArchivoService;
import com.hiportafolio.util.Constants;
import com.hiportafolio.util.FileUtil;
import com.hiportafolio.util.ValidationUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * DescargarArchivoServlet - Fuerza la descarga del archivo.
 * GET /archivos/descargar?id=X
 * @author HiPortafolio
 */
public class DescargarArchivoServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(DescargarArchivoServlet.class.getName());
    private final ArchivoService archivoService = new ArchivoService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        int id = ValidationUtil.parseIntSeguro(req.getParameter(Constants.PARAM_ID));
        if (id <= 0) { resp.sendError(HttpServletResponse.SC_BAD_REQUEST); return; }

        try {
            Archivo archivo = archivoService.buscarPorId(id);
            String rutaBase = FileUtil.getUploadRoot(getServletContext().getRealPath("/"));
            try (InputStream contenido = archivoService.abrirArchivo(archivo, rutaBase)) {
                resp.setContentType("application/octet-stream");
                resp.setContentLengthLong(archivo.getTamano());
                resp.setHeader("Content-Disposition",
                    "attachment; filename=\"" + archivo.getNombreOriginal() + "\"");
                resp.setHeader("Cache-Control", "no-cache");
                contenido.transferTo(resp.getOutputStream());
            }

        } catch (ApplicationException | NoSuchFileException e) {
            LOGGER.log(Level.WARNING, "Archivo no encontrado al descargar: id=" + id);
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
