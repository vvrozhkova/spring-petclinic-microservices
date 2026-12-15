package org.springframework.samples.petclinic.customers.outbox;

public final class EventTopics {

    public static final String OWNERS = "petclinic.owners";
    public static final String PETS = "petclinic.pets";

    private EventTopics() {
    }
}
