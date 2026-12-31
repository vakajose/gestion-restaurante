# Manual 04 · Pago a Entrenadores en Planes de Varias Disciplinas

> **Audiencia:** Dueños, administradores y encargados de gimnasio.  
> **Objetivo:** Que cada ingreso de un socio cuente a la disciplina correcta y que cada entrenador reciba su parte.

![A qué disciplina cuenta cada ingreso](./diagrams/como_se_cuenta_un_ingreso.svg)

---

## Antes de empezar

1. En el plan, registra sus **disciplinas y el reparto** ([Manual 01](./01_planes_y_pos.md)). El porcentaje indica qué parte de lo pagado corresponde a cada una.
2. Asigna a cada entrenador su política de pago en **Personal**.

Los planes sin disciplinas se siguen contando por horario, como antes.

## Paso 1 · Elegir cómo se cuentan los ingresos (una regla por sucursal)

1. Entra a **Personal → Políticas de Pago**.
2. En la tarjeta **Cómo se cuentan los ingresos**, pulsa **Cambiar**.
3. Elige una opción:
   - **Horario del contrato + respaldo automático** (recomendada): primero lo que ajuste el operador, luego el horario habitual del socio y al final la prioridad del plan.
   - **Prioridad automática:** según la hora, la prioridad y el cupo del plan.
   - **Solo asignación manual del operador:** cada ingreso queda pendiente hasta que alguien elija.
4. En **Ajuste avanzado de reglas** puedes cambiar el orden, los minutos de tolerancia y permitir que cajeros o recepcionistas ajusten ingresos (además necesitan el permiso **Ajustar Disciplina de un Ingreso**).

## Paso 2 · Si el socio entra varias veces el mismo día

En las políticas **Participación sobre valor de sesión** con la opción **Dividir entre días o sesiones asignados al plan**, elige:

- **Repartir cuota diaria entre ingresos del mismo día:** el valor de ese día se divide entre sus ingresos.
- **Sin tope diario:** cada ingreso vale la tarifa completa.

Dos marcaciones seguidas en la misma disciplina dentro de la ventana anti-rebote cuentan una sola vez.

## Paso 3 · Revisar antes de pagar

Revisa en la **Bitácora de Ingresos** los que digan **Pendiente de revisión**: no suman a ningún entrenador hasta que alguien elija la disciplina. Si el día de un ingreso ya se le pagó a un entrenador de esas disciplinas, el ingreso **no se puede ajustar**; para corregir un pago, usa un bono o descuento en el siguiente corte.

> ⚠️ Si cambias las disciplinas o porcentajes de un plan, los períodos que aún no liquidaste se calculan con los valores nuevos. Al guardar puedes crear un plan nuevo para no afectarlos ([Manual 01](./01_planes_y_pos.md)).
