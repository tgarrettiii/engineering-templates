package com.__PKG_NAME__;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.Map;

@Path("/api/__SERVICE_NAME__")
public class ServiceResource {

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, String> status() {
        return Map.of("service", "__SERVICE_NAME__", "status", "ok");
    }
}
