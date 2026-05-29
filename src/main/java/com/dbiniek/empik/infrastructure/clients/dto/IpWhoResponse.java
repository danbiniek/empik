package com.dbiniek.empik.infrastructure.clients.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record IpWhoResponse(@JsonProperty("country_code") String countryCode) {
}
