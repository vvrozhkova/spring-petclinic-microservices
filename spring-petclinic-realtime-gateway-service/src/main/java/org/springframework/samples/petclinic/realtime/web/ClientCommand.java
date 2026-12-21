package org.springframework.samples.petclinic.realtime.web;

public record ClientCommand(String type, Integer vetId, String date) {
}
