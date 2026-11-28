package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "vertical_programs")
@IdClass(VerticalProgram.Pk.class)
class VerticalProgram {

    @Id
    @Column(name = "vertical_code", length = 40, nullable = false)
    private String verticalCode;

    @Id
    @Column(name = "program_code", length = 64, nullable = false)
    private String programCode;

    @Column(name = "is_default_enabled", nullable = false)
    private boolean defaultEnabled = true;

    protected VerticalProgram() {
    }

    VerticalProgram(String verticalCode, String programCode, boolean defaultEnabled) {
        this.verticalCode = verticalCode;
        this.programCode = programCode;
        this.defaultEnabled = defaultEnabled;
    }

    public String getVerticalCode() {
        return verticalCode;
    }

    public String getProgramCode() {
        return programCode;
    }

    public boolean isDefaultEnabled() {
        return defaultEnabled;
    }

    public void setDefaultEnabled(boolean defaultEnabled) {
        this.defaultEnabled = defaultEnabled;
    }

    public static class Pk implements Serializable {
        private static final long serialVersionUID = 1L;
        private String verticalCode;
        private String programCode;

        public Pk() {
        }

        public Pk(String verticalCode, String programCode) {
            this.verticalCode = verticalCode;
            this.programCode = programCode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Pk pk)) return false;
            return Objects.equals(verticalCode, pk.verticalCode)
                && Objects.equals(programCode, pk.programCode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(verticalCode, programCode);
        }
    }
}
