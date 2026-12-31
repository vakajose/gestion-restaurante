import { useMemo, useState } from 'react';
import { BookOpen, Search, ShieldCheck, Printer, Layers, Activity, CheckCircle2, Info } from 'lucide-react';
import { Card } from '../components/Card';

interface PlatformWikiArticle {
  id: string;
  category: 'Operación SaaS' | 'Verticales y Empresas' | 'Seguridad y Accesos' | 'Soporte al Cliente';
  title: string;
  summary: string;
  steps: string[];
  tips: string[];
}

const PLATFORM_WIKI_ARTICLES: PlatformWikiArticle[] = [
  {
    id: 'tenant-verticals',
    category: 'Verticales y Empresas',
    title: 'Alta de Empresas y Selección de Rubro (Vertical)',
    summary:
      'Cómo registrar nuevos clientes comerciales, asignar su rubro inicial y personalizar su experiencia desde el primer día.',
    steps: [
      'Ingresa a Inquilinos y pulsa Crear Inquilino para completar razón social, identificador único de acceso y datos del administrador inicial.',
      'Elige el rubro del negocio: Restaurante habilita menús del día, combos y preparación; Gimnasio activa socios con pase QR, planes de membresía, recepción y kiosco.',
      'Si el negocio aún requiere confirmación de alcance en otros giros comerciales marcados como Próximamente, utiliza el perfil Vacío y habilita sus módulos manualmente.',
      'Entrega al dueño el enlace directo de su empresa y su contraseña temporal; al primer ingreso se le guiará paso a paso para activar su catálogo.',
    ],
    tips: [
      'Desde la ficha de cada inquilino en la pestaña Programas y Menú puedes activar o restringir pantallas puntuales sin cambiar de plan.',
      'Cada rubro configura automáticamente el diseño visual y las etiquetas de su menú lateral para hablar el idioma del negocio.',
    ],
  },
  {
    id: 'plans-quotas',
    category: 'Operación SaaS',
    title: 'Planes Comerciales, Límites y Períodos de Gracia',
    summary:
      'Administración de cupos por sucursal, usuarios e ítems de catálogo, junto con renovaciones y suspensiones ordenadas.',
    steps: [
      'En Planes Comerciales define cuántas sucursales, usuarios operativos, ítems vendibles y registros de almacén incluye cada suscripción (o márcalos como ilimitados).',
      'Asigna el plan correspondiente al crear una empresa o realiza mejoras de nivel en cualquier momento desde la ficha del inquilino.',
      'Supervisa el consumo en las barras de cuota: cuando un negocio se acerque al tope podrás sugerir un cambio de plan antes de que alcance el límite.',
      'Si vence el ciclo de facturación, otorga un Período de Gracia temporal para no interrumpir la atención de caja mientras se regulariza el pago.',
    ],
    tips: [
      'Los cambios de estado entre Prueba, Activo, Gracia y Suspendido quedan registrados en el historial para respaldo comercial.',
    ],
  },
  {
    id: 'thermal-printing-security',
    category: 'Soporte al Cliente',
    title: 'Soporte de Impresoras Térmicas y Estaciones de Ticket',
    summary:
      'Guía práctica para orientar a tus clientes al conectar impresoras de 58 mm u 80 mm en mostrador, Bluetooth, USB o red local.',
    steps: [
      'Recomienda comenzar con la impresión estándar del navegador o por Bluetooth / cable USB directo en mostradores con un único punto de cobro.',
      'Cuando una sucursal comparta una impresora térmica conectada por cable de red o WiFi dentro del local, habilita la impresión en red local desde parámetros.',
      'Pide al cliente ingresar la dirección local asignada a su impresora y utilizar los puertos estándar de impresora térmica de recibos.',
      'Verifica siempre con una impresión de prueba para validar cortes, márgenes y apertura del cajón de efectivo.',
    ],
    tips: [
      'Por seguridad de la red del cliente, la impresión directa en red local viene apagada por defecto y restringe conexiones hacia direcciones externas no autorizadas.',
    ],
  },
  {
    id: 'rbac-audit',
    category: 'Seguridad y Accesos',
    title: 'Control de Administradores, Seguridad y Auditoría',
    summary:
      'Buenas prácticas para separar el panel administrativo SaaS de la operación diaria de las empresas cliente y auditar cada acción.',
    steps: [
      'El portal de plataforma es exclusivo para el equipo administrador del servicio; los cajeros y encargados de cada negocio operan únicamente en su enlace propio.',
      'Crea cuentas individuales en Administradores Plataforma asignando el rol adecuado y reservando los permisos globales solo para responsables principales.',
      'Cuando un nuevo operador reciba una clave temporal de ingreso, el sistema le pedirá actualizar su contraseña antes de operar en el panel.',
      'Consulta Observabilidad y Bitácora para revisar cambios de plan, habilitación de módulos, ingresos al sistema y alertas de servicio.',
    ],
    tips: [
      'Evita compartir usuarios entre operadores del Backoffice para mantener trazabilidad exacta en la bitácora de auditoría.',
    ],
  },
  {
    id: 'observability-support',
    category: 'Operación SaaS',
    title: 'Monitoreo Diario y Atención Preventiva a Sucursales',
    summary:
      'Cómo usar el tablero de Observabilidad y la gestión de inquilinos para detectar empresas próximas a vencer o con alta demanda.',
    steps: [
      'Revisa diariamente el Tablero Principal para monitorear inquilinos activos, en período de prueba, en gracia o suspendidos.',
      'Utiliza Observabilidad para filtrar eventos recientes por empresa o fecha ante cualquier consulta de soporte.',
      'En Procesos Fallidos, atiende lo que diga Requiere atención: corrige la causa que indica el error y pulsa Reintentar.',
      'Ante solicitudes de nuevas herramientas para un cliente puntual, revisa la pestaña Programas y Menú del inquilino para conceder acceso sin esperar despliegues.',
    ],
    tips: [
      'Un seguimiento proactivo a empresas en período de prueba aumenta la tasa de conversión sin afectar su ritmo de ventas.',
    ],
  },
];

export function WikiPage() {
  const [searchTerm, setSearchTerm] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string>('TODAS');
  const [selectedId, setSelectedId] = useState<string>(PLATFORM_WIKI_ARTICLES[0].id);

  const categories = useMemo(
    () => ['TODAS', ...Array.from(new Set(PLATFORM_WIKI_ARTICLES.map((a) => a.category)))],
    [],
  );

  const filteredArticles = useMemo(() => {
    const query = searchTerm.trim().toLowerCase();
    return PLATFORM_WIKI_ARTICLES.filter((article) => {
      if (selectedCategory !== 'TODAS' && article.category !== selectedCategory) {
        return false;
      }
      if (!query) {
        return true;
      }
      return (
        article.title.toLowerCase().includes(query) ||
        article.summary.toLowerCase().includes(query) ||
        article.category.toLowerCase().includes(query) ||
        article.steps.some((s) => s.toLowerCase().includes(query)) ||
        article.tips.some((t) => t.toLowerCase().includes(query))
      );
    });
  }, [searchTerm, selectedCategory]);

  const activeArticle = useMemo(
    () => filteredArticles.find((a) => a.id === selectedId) ?? filteredArticles[0] ?? null,
    [filteredArticles, selectedId],
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 dark:text-white flex items-center gap-2.5">
            <BookOpen className="h-6 w-6 text-primary" />
            <span>Wiki y Manuales de Plataforma</span>
          </h1>
          <p className="text-sm text-slate-600 dark:text-slate-400 mt-1">
            Guías operativas paso a paso para administradores y equipo de soporte comercial.
          </p>
        </div>
      </div>

      <Card className="p-4 sm:p-5 space-y-3.5">
        <div className="flex flex-col sm:flex-row sm:items-center gap-3">
          <div className="relative flex-1">
            <Search className="h-4 w-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="search"
              data-testid="bo-wiki-search"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Buscar en manuales operativos (ej: verticales, cuotas, impresión, seguridad)..."
              className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 text-sm text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-primary/40"
            />
          </div>
          <span className="text-xs font-semibold text-slate-500 dark:text-slate-400 shrink-0">
            {filteredArticles.length} guía(s) disponibles
          </span>
        </div>

        <div className="flex flex-wrap gap-2">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setSelectedCategory(cat)}
              className={`px-3.5 py-1.5 rounded-full text-xs font-semibold transition-all cursor-pointer ${
                selectedCategory === cat
                  ? 'bg-[#3b66e0] text-white shadow-xs'
                  : 'bg-slate-100 text-slate-700 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700'
              }`}
            >
              {cat === 'TODAS' ? 'Todos los manuales' : cat}
            </button>
          ))}
        </div>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-4 lg:sticky lg:top-6 space-y-2.5" data-testid="bo-wiki-list">
          {filteredArticles.length === 0 ? (
            <Card className="p-5 text-sm text-slate-500 text-center">
              Sin resultados para “{searchTerm}”.
            </Card>
          ) : (
            filteredArticles.map((article) => {
              const isSelected = activeArticle?.id === article.id;
              return (
                <button
                  key={article.id}
                  type="button"
                  data-testid={`bo-wiki-item-${article.id}`}
                  onClick={() => setSelectedId(article.id)}
                  className={`w-full text-left p-4 rounded-2xl border transition-all relative overflow-hidden cursor-pointer ${
                    isSelected
                      ? 'border-[#3b66e0] bg-blue-50/75 dark:bg-indigo-950/60 shadow-sm'
                      : 'border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 hover:border-blue-300'
                  }`}
                >
                  {isSelected && (
                    <span className="absolute left-0 top-3 bottom-3 w-1 rounded-r-full bg-[#3b66e0]" />
                  )}
                  <span className="text-[11px] font-bold uppercase tracking-wider text-[#3b66e0] dark:text-blue-400">
                    {article.category}
                  </span>
                  <h2 className="text-sm font-bold text-slate-900 dark:text-white mt-0.5">
                    {article.title}
                  </h2>
                  <p className="text-xs text-slate-600 dark:text-slate-400 mt-1 line-clamp-2">
                    {article.summary}
                  </p>
                </button>
              );
            })
          )}
        </div>

        <Card className="lg:col-span-8 p-6 sm:p-8">
          <div data-testid="bo-wiki-reader" className="space-y-6">
            {activeArticle ? (
              <>
                <header className="pb-5 border-b border-slate-200 dark:border-slate-700 space-y-2">
                  <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 dark:bg-blue-950/50 text-[#3b66e0] dark:text-blue-300 text-xs font-semibold">
                    {activeArticle.category === 'Seguridad y Accesos' ? (
                      <ShieldCheck className="h-3.5 w-3.5" />
                    ) : activeArticle.category === 'Soporte al Cliente' ? (
                      <Printer className="h-3.5 w-3.5" />
                    ) : activeArticle.category === 'Operación SaaS' ? (
                      <Activity className="h-3.5 w-3.5" />
                    ) : (
                      <Layers className="h-3.5 w-3.5" />
                    )}
                    <span>{activeArticle.category}</span>
                  </div>
                  <h2 className="text-xl sm:text-2xl font-bold text-slate-900 dark:text-white">
                    {activeArticle.title}
                  </h2>
                  <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">
                    {activeArticle.summary}
                  </p>
                </header>

                <div className="space-y-3">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400 flex items-center gap-1.5">
                    <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                    <span>Flujo Operativo Paso a Paso</span>
                  </h3>
                  <ol className="space-y-2.5">
                    {activeArticle.steps.map((step, idx) => (
                      <li
                        key={step}
                        className="flex items-start gap-3 p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60 border border-slate-200/80 dark:border-slate-700/80 text-sm text-slate-700 dark:text-slate-300"
                      >
                        <span className="shrink-0 w-6 h-6 rounded-full bg-[#3b66e0]/15 text-[#3b66e0] dark:text-blue-300 text-xs font-bold flex items-center justify-center mt-0.5">
                          {idx + 1}
                        </span>
                        <span className="leading-relaxed">{step}</span>
                      </li>
                    ))}
                  </ol>
                </div>

                <div className="p-4 rounded-xl bg-blue-50/70 dark:bg-blue-950/30 border border-blue-200/80 dark:border-blue-800/50 space-y-2">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-[#3b66e0] dark:text-blue-300 flex items-center gap-1.5">
                    <Info className="h-4 w-4" />
                    <span>Recomendaciones Operativas</span>
                  </h3>
                  {activeArticle.tips.map((tip) => (
                    <p key={tip} className="text-sm text-slate-700 dark:text-slate-300 leading-relaxed">
                      {tip}
                    </p>
                  ))}
                </div>
              </>
            ) : (
              <p className="text-sm text-slate-500 text-center py-8">
                Selecciona una guía para ver sus pasos operativos.
              </p>
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
