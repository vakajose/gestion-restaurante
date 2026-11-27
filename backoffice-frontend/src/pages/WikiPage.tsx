import { useMemo, useState } from 'react';
import { BookOpen, Search, ShieldCheck, Terminal, Layers } from 'lucide-react';
import { Card } from '../components/Card';

interface PlatformWikiArticle {
  id: string;
  category: 'Operación SaaS' | 'Verticales & Onboarding' | 'Seguridad & RBAC' | 'Soporte Técnico';
  title: string;
  summary: string;
  highlights: string[];
  details: string[];
}

const PLATFORM_WIKI_ARTICLES: PlatformWikiArticle[] = [
  {
    id: 'tenant-verticals',
    category: 'Verticales & Onboarding',
    title: 'Aprovisionamiento de Empresas y Perfiles Verticales',
    summary: 'Reglas para habilitar inquilinos según su rubro (RESTAURANT y GYM activos; RETAIL próximamente).',
    highlights: [
      'RESTAURANT habilita automáticamente Menús del Día, Modificadores/Combos, Recetas BOM y Comandas.',
      'GYM habilita módulos de Socios QR/CI, Planes con Triggers N:M, Recepción en vivo y Kiosco autónomo.',
      'RETAIL permanece bloqueado con badge Próximamente (status HTTP 400 si se intenta registrar por API).',
      'Desde Inquilinos → Crear Inquilino puedes seleccionar plantilla inicial (Fast Food, Tradicional, Café/Bar, Gym Estándar o Vacío).',
    ],
    details: [
      'El perfil vertical se expone al ERP mediante GET /api/v1/company/vertical-profile y adapta el sidebar declarativo sin alterar el núcleo de inventario.',
      'El usuario dueño recibe su enlace único /t/:slug en el Paso 0 de la Guía Inicial.',
    ],
  },
  {
    id: 'plans-quotas',
    category: 'Operación SaaS',
    title: 'Gestión de Planes SaaS, Límites de Cuota y Períodos de Gracia',
    summary: 'Cómo administrar planes por sucursal/usuario y gestionar bloqueos comerciales.',
    highlights: [
      'Cada plan define cuotas máximas de sucursales, usuarios y volumen operativo mensual.',
      'Los cambios de estado (TRIAL, ACTIVE, GRACE_PERIOD, SUSPENDED) se auditan automáticamente en Observabilidad.',
      'Las cuotas ilimitadas se configuran explícitamente con bandera ilimitada por dimensión.',
    ],
    details: [
      'Cuando un tenant excede temporalmente el plazo de renovación pasa a GRACE_PERIOD con tracking transaccional ACID antes de suspensión.',
    ],
  },
  {
    id: 'thermal-printing-security',
    category: 'Soporte Técnico',
    title: 'Impresión Térmica ESC/POS y Seguridad de Red Local',
    summary: 'Canales soportados en el ERP de clientes y parámetros de endurecimiento para puente TCP/LAN.',
    highlights: [
      'Por defecto los terminales usan Iframe HTML, Bluetooth BLE o Web USB/Serial directamente desde el navegador.',
      'El parámetro reporting.tcp_printing_enabled inicia desactivado (false) por seguridad.',
      'Cuando se activa en servidores locales, solo permite IPs privadas RFC1918/loopback y puertos 9100–9109 (bloqueo anti-SSRF).',
    ],
    details: [
      'Nunca habilites reporting.tcp_printing_enabled en despliegues Cloud multi-tenant expuestos sin túnel VPN dedicado a la sucursal.',
    ],
  },
  {
    id: 'rbac-audit',
    category: 'Seguridad & RBAC',
    title: 'Segregación Control Plane (JWT) y Auditoría de Plataforma',
    summary: 'Principios de aislamiento entre administradores SaaS y clientes ERP operativos.',
    highlights: [
      'El Backoffice emite tokens JWT con audiencia platform-backoffice segregada del esquema de inquilinos.',
      'Solo el rol SUPERADMIN puede crear, suspender o rotar otros administradores desde Admins Plataforma.',
      'Todo cambio de plan, marca o tenant registra evento inmutable en Observabilidad & Logs.',
    ],
    details: [
      'Si un operador ingresa con clave temporal (mustChangePassword=true), AppRoutes fuerza la redirección a /profile hasta renovar su contraseña.',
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
        article.highlights.some((h) => h.toLowerCase().includes(query)) ||
        article.details.some((d) => d.toLowerCase().includes(query))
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
            Guías operativas y de seguridad para administradores del Control Plane SaaS.
          </p>
        </div>
      </div>

      <Card className="p-4 space-y-3">
        <div className="relative">
          <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            data-testid="bo-wiki-search"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Buscar en manuales de Backoffice (ej: verticales, ssrf, cuotas, rbac)..."
            className="w-full pl-9 pr-4 py-2 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 text-sm text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-primary/40"
          />
        </div>

        <div className="flex flex-wrap gap-2">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setSelectedCategory(cat)}
              className={`px-3 py-1 rounded-full text-xs font-semibold transition-[border-color,opacity] ${
                selectedCategory === cat
                  ? 'bg-[#3b66e0] text-white'
                  : 'bg-slate-100 text-slate-700 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700'
              }`}
            >
              {cat === 'TODAS' ? 'Todos los manuales' : cat}
            </button>
          ))}
        </div>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        <div className="lg:col-span-4 space-y-2.5" data-testid="bo-wiki-list">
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
                  className={`w-full text-left p-4 rounded-xl border transition-[border-color,box-shadow] ${
                    isSelected
                      ? 'border-[#3b66e0] bg-blue-50/70 dark:bg-indigo-950/60 shadow-sm'
                      : 'border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 hover:border-blue-300'
                  }`}
                >
                  <span className="text-[11px] font-bold uppercase tracking-wider text-[#3b66e0] dark:text-blue-400">
                    {article.category}
                  </span>
                  <h2 className="text-sm font-bold text-slate-900 dark:text-white mt-0.5">
                    {article.title}
                  </h2>
                  <p className="text-xs text-slate-600 dark:text-slate-400 mt-1">
                    {article.summary}
                  </p>
                </button>
              );
            })
          )}
        </div>

        <Card className="lg:col-span-8 p-6">
          <div data-testid="bo-wiki-reader" className="space-y-5">
            {activeArticle ? (
              <>
                <header className="pb-4 border-b border-slate-200 dark:border-slate-700 space-y-1.5">
                  <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-50 dark:bg-blue-950/50 text-[#3b66e0] dark:text-blue-300 text-xs font-semibold">
                    {activeArticle.category === 'Seguridad & RBAC' ? (
                      <ShieldCheck className="h-3.5 w-3.5" />
                    ) : activeArticle.category === 'Soporte Técnico' ? (
                      <Terminal className="h-3.5 w-3.5" />
                    ) : (
                      <Layers className="h-3.5 w-3.5" />
                    )}
                    <span>{activeArticle.category}</span>
                  </div>
                  <h2 className="text-xl font-bold text-slate-900 dark:text-white">
                    {activeArticle.title}
                  </h2>
                  <p className="text-sm text-slate-600 dark:text-slate-400">{activeArticle.summary}</p>
                </header>

                <div className="space-y-3">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                    Puntos Clave de Operación
                  </h3>
                  <ul className="list-disc pl-5 space-y-2 text-sm text-slate-700 dark:text-slate-300">
                    {activeArticle.highlights.map((item) => (
                      <li key={item}>{item}</li>
                    ))}
                  </ul>
                </div>

                <div className="p-4 rounded-xl bg-slate-50 dark:bg-slate-800/70 border border-slate-200 dark:border-slate-700 space-y-2">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                    Notas Técnicas y Gobernanza
                  </h3>
                  {activeArticle.details.map((note) => (
                    <p key={note} className="text-sm text-slate-700 dark:text-slate-300 leading-relaxed">
                      {note}
                    </p>
                  ))}
                </div>
              </>
            ) : (
              <p className="text-sm text-slate-500 text-center py-6">
                Selecciona un manual para ver sus instrucciones detalladas.
              </p>
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
