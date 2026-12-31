-- TASK-1128 / ADR-0045: "Finanzas y Arqueos" pasa a "Supervisión de Ventas" y es de quien supervisa turnos.
UPDATE system_programs
SET default_label = 'Supervisión de Ventas', default_short_label = 'Supervisión'
WHERE code = 'FINANCE_REPORTS';

UPDATE program_permissions SET relation_type = 'OPTIONAL_ACTION'
WHERE program_code = 'FINANCE_REPORTS' AND permission_code = 'finance:reports';

UPDATE program_permissions SET relation_type = 'REQUIRED_ACCESS'
WHERE program_code = 'FINANCE_REPORTS' AND permission_code = 'finance:shifts_supervisor';
