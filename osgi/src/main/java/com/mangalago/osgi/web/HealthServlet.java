package com.mangalago.osgi.web;

import jakarta.servlet.Servlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.osgi.service.component.annotations.Component;

import java.io.IOException;

@Component(
    service = Servlet.class,
    property = "osgi.http.whiteboard.servlet.pattern=/api/health"
)
public final class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":\"UP\",\"runtime\":\"osgi\"}");
    }
}
