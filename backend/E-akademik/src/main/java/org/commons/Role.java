package org.commons;

public enum Role {
    RESIDENT, STAFF, ADMIN;

    @Override
    public String toString() {
        return super.toString();
    }

    public String asAuthority() {
        return "ROLE_" + this.name();
    }
}
