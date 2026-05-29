package com.dbiniek.empik.infrastructure.clients;

public class GeoLocationUnavailableException extends RuntimeException {
    public GeoLocationUnavailableException(String ip) {
        super("Geolocation for ip: " + ip + " is unavailable");
    }
}
