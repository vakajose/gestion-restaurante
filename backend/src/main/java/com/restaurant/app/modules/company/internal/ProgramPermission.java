package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "program_permissions")
@IdClass(ProgramPermission.Pk.class)
class ProgramPermission {

    @Id
    @Column(name = "program_code", length = 64, nullable = false)
    private String programCode;

    @Id
    @Column(name = "permission_code", length = 100, nullable = false)
    private String permissionCode;

    @Column(name = "relation_type", length = 24, nullable = false)
    private String relationType = "REQUIRED_ACCESS";

    protected ProgramPermission() {
    }

    ProgramPermission(String programCode, String permissionCode, String relationType) {
        this.programCode = programCode;
        this.permissionCode = permissionCode;
        this.relationType = relationType != null ? relationType : "REQUIRED_ACCESS";
    }

    public String getProgramCode() {
        return programCode;
    }

    public String getPermissionCode() {
        return permissionCode;
    }

    public String getRelationType() {
        return relationType;
    }

    public static class Pk implements Serializable {
        private static final long serialVersionUID = 1L;
        private String programCode;
        private String permissionCode;

        public Pk() {
        }

        public Pk(String programCode, String permissionCode) {
            this.programCode = programCode;
            this.permissionCode = permissionCode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Pk pk)) return false;
            return Objects.equals(programCode, pk.programCode)
                && Objects.equals(permissionCode, pk.permissionCode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(programCode, permissionCode);
        }
    }
}
