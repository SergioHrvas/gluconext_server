[English](README.md) · [Español](README.es.md)

# GlucoNext Webapp

Aplicación web para médicos e investigadores que permite visualizar datos de glucosa, actividad física, analíticas predictivas y recomendaciones de los pacientes monitorizados en la plataforma GlucoNext.

## Stack tecnológico

| Categoría | Tecnología |
|-----------|------------|
| Framework | React 19, TypeScript 5.9 |
| Build | Vite 7 (SWC) |
| Routing | React Router DOM 7 |
| Estado global | Zustand 5 |
| Data fetching | TanStack React Query 5 |
| HTTP | Axios |
| Validación | Zod 4 |
| Autenticación | Keycloak JS 26 (PKCE S256) |
| UI | Tailwind CSS 4, MUI X-Charts 8, Headless UI, Heroicons, Bootstrap Icons |
| Notificaciones | React Toastify |
| Producción | Nginx (multi-stage Docker) |
| Tests | Vitest 4, Testing Library, MSW 2, Playwright |

## Estructura del proyecto

```
src/
├── components/          # Componentes reutilizables
│   ├── DashboardSelectionCard.tsx
│   ├── DateDataListCard.tsx
│   ├── DateRangeFilterCard.tsx
│   ├── Logo.tsx
│   ├── NavMenu.tsx
│   └── StudyPatientCard.tsx
├── constants/           # Constantes de tipos de datos y analíticas
├── hooks/               # Custom hooks (TanStack Query wrappers)
│   ├── useAnalytics.tsx
│   ├── useDoctorPatients.tsx
│   ├── usePatientData.tsx
│   └── useRecommendations.tsx
├── layouts/             # Layouts de la aplicación
│   ├── AppLayout.tsx    # Layout protegido (redirige a /login si no autenticado)
│   └── AuthLayout.tsx   # Layout público
├── lib/
│   └── axios.ts         # Instancia Axios con baseURL = VITE_API_URL
├── pages/               # Páginas / vistas
│   ├── DashboardPage.tsx
│   ├── GlucoseDataPage.tsx
│   ├── StepDataPage.tsx
│   ├── AnalyticsPage.tsx
│   ├── RecommendationsPage.tsx
│   └── LoginPage.tsx
├── provider/
│   └── AuthProvider.tsx # Context de autenticación (Keycloak)
├── services/            # Servicios de API (llamadas HTTP)
│   ├── AuthService.ts
│   ├── DoctorPatientService.ts
│   ├── PatientDataService.ts
│   ├── PatientAnalyticsService.ts
│   └── PatientRecommendationService.ts
├── stores/
│   └── patientStore.ts  # Store Zustand (paciente y estudio seleccionado)
├── types/               # Tipos TypeScript + schemas Zod
├── utils/               # Lógica pura reutilizable (dashboard, glucosa, fechas)
├── main.tsx             # Entry point
└── router.tsx           # Definición de rutas

tests/                   # Tests (no se incluyen en el build)
├── setup.ts             # Arranque global (MSW, jest-dom, cleanup)
├── render.tsx           # Helpers renderWithRouter / renderAppLayout
├── renderHook.tsx       # renderHookWithQuery + QueryClient de prueba
├── fixtures.ts          # Datos de prueba compartidos
├── mocks/               # Mocks compartidos (p. ej. useAuth)
├── msw/                 # Handlers y servidor mock del Doctor BFF
├── components/
├── layouts/
├── hooks/               # Integración hook + React Query + MSW
├── pages/               # Integración de pantallas (Dashboard, …)
├── types/
├── services/
├── utils/
├── constants/
└── stores/
```

## Rutas

| Ruta | Página | Descripción |
|------|--------|-------------|
| `/` | `DashboardPage` | Dashboard con selector de paciente/estudio y resumen de datos recientes |
| `/login` | `LoginPage` | Inicio de sesión con Keycloak |
| `/glucose-data/:study/:patient` | `GlucoseDataPage` | Datos de glucosa con gráficos de líneas y filtros por fecha/tipo |
| `/step-data/:study/:patient` | `StepDataPage` | Datos de pasos con gráficos de líneas y filtros por fecha |
| `/analytics/:study/:patient` | `AnalyticsPage` | Predicciones analíticas (media, regresión lineal ponderada) |
| `/recommendations/:study/:patient` | `RecommendationsPage` | Recomendaciones generadas por umbrales de predicción |

Todas las rutas excepto `/login` están protegidas por `AppLayout`, que redirige a `/login` si el usuario no está autenticado.

## Autenticación

Usa Keycloak JS con flujo Authorization Code + PKCE (S256):

1. Al cargar la app, `AuthProvider` ejecuta `initAuth()` con estrategia `check-sso`.
2. Si no hay sesión, `AppLayout` redirige a `/login`.
3. El botón de login invoca `keycloak.login()`, que redirige al formulario de Keycloak.
4. Tras autenticarse, se configura un refresh automático del token cada 60 segundos.
5. El token Bearer se inyecta en cada petición HTTP a través de los servicios.

## Comunicación con el backend

La webapp se comunica exclusivamente con el **Doctor BFF** a través de una instancia Axios configurada con `VITE_API_URL`.

| Servicio | Endpoint | Método | Descripción |
|----------|----------|--------|-------------|
| `DoctorPatientService` | `/my-patients` | GET | Pacientes asignados al doctor autenticado |
| `PatientDataService` | `/data-queries` | POST | Datos de glucosa y pasos (filtros por fecha, tipo, estudio, paciente) |
| `PatientAnalyticsService` | `/analytics-queries` | POST | Predicciones analíticas (media, regresión lineal ponderada) |
| `PatientRecommendationService` | `/recommendations-queries` | POST | Recomendaciones del paciente |

Cada servicio tiene un hook TanStack Query asociado (`useDoctorPatients`, `usePatientData`, `useAnalytics`, `useRecommendations`) que gestiona cache, estados de carga y refetch automático.

## Variables de entorno

| Variable | Descripción |
|----------|-------------|
| `VITE_BASE_URL` | Base path de la app (para deploys en subdirectorio, ej: `/app/`) |
| `VITE_API_URL` | URL base del Doctor BFF (ej: `http://localhost:9090`) |
| `VITE_KEYCLOAK_URL` | URL del servidor Keycloak |
| `VITE_KEYCLOAK_REALM` | Realm de Keycloak |
| `VITE_KEYCLOAK_CLIENT_ID` | Client ID registrado en Keycloak |
Las variables se proporcionan externamente (docker-compose o `.env` local). No se incluye archivo `.env` en el repositorio.

## Desarrollo

### Requisitos

- Node.js 22+
- npm

### Puesta en marcha

```bash
npm install
npm run dev
```

Crear un archivo `.env` en la raíz del proyecto con las variables de entorno necesarias antes de ejecutar.

### Scripts disponibles

| Script | Comando | Descripción |
|--------|---------|-------------|
| `dev` | `vite` | Servidor de desarrollo con HMR |
| `build` | `tsc -b && vite build` | Compilación TypeScript + build de producción |
| `lint` | `eslint .` | Análisis estático del código |
| `preview` | `vite preview` | Previsualización del build de producción |
| `test` | `vitest run` | Ejecuta todos los tests una vez |
| `test:watch` | `vitest` | Tests en modo watch |
| `test:coverage` | `vitest run --coverage` | Tests con informe de cobertura |
| `test:e2e` | `playwright test` | Tests E2E en Chromium (arranca Vite en modo E2E) |
| `test:e2e:ui` | `playwright test --ui` | E2E con interfaz de Playwright |
| `test:e2e:headed` | `playwright test --headed` | E2E con navegador visible |

### Tests

Los tests viven en `tests/`, separados del código de producción en `src/`. La estructura de carpetas dentro de `tests/` replica `src/` (por ejemplo `tests/services/DoctorPatientService.test.ts` prueba `src/services/DoctorPatientService.ts`).

| Herramienta | Uso |
|-------------|-----|
| [Vitest](https://vitest.dev/) | Runner y aserciones |
| [Testing Library](https://testing-library.com/docs/react-testing-library/intro/) | Render de componentes y consultas orientadas al usuario |
| [MSW](https://mswjs.io/) | Mock HTTP del Doctor BFF en tests de servicios |

**Aliases en tests:**

| Alias | Ruta | Descripción |
|-------|------|-------------|
| `@/` | `src/` | Código bajo prueba |
| `@tests/` | `tests/` | Fixtures, MSW, mocks y helpers de render |

**Pirámide actual:**

| Capa | Carpeta | Ejemplos |
|------|---------|----------|
| Unitarios | `types/`, `constants/`, `utils/`, `stores/`, `services/` | Schemas Zod, filtros, store Zustand, servicios con MSW |
| Integración (hooks) | `hooks/` | `usePatientData`, `useDoctorPatients` + React Query + auth mock + MSW |
| Integración (páginas) | `pages/` | Todas las páginas de datos (`Dashboard`, glucosa, pasos, analíticas, recomendaciones) |
| Componentes | `components/`, `layouts/` | `DashboardSelectionCard`, `DateRangeFilterCard`, `NavMenu`, `AppLayout` |

Los tests de componentes usan **jsdom** y simulan interacciones visibles (roles, labels, clics). La autenticación se mockea en `tests/mocks/auth.ts`; las rutas se montan con `MemoryRouter` vía `tests/render.tsx`.

Los tests de **hooks** comprueban el cableado real entre el hook, TanStack Query, el servicio y MSW (sin montar páginas completas). Cada test usa un `QueryClient` con `retry: false`.

**Helpers útiles:**

- `renderWithRouter(ui)` — componente suelto con router
- `renderAppLayout({ route, outlet, auth })` — layout protegido con `<Outlet />`
- `renderHookWithQuery(hook, { auth })` — hook dentro de `QueryClientProvider`
- `renderDashboardPage({ route })` — `DashboardPage` con Query, router y rutas hijas
- `renderGlucoseDataPage({ studyId, patientId, route })` — `GlucoseDataPage` (mock de `LineChart`)
- `renderStepDataPage({ studyId, patientId, route })` — `StepDataPage` (mock de `LineChart`)
- `renderAnalyticsPage(...)` / `renderRecommendationsPage(...)` — analíticas y recomendaciones
- `resetPatientStore()` — limpia selección de paciente/estudio entre tests
- `mockAuthState({ isAuthenticated, isLoading, user, logout })` — estado de sesión

En CI, el job `web-gluconext` ejecuta `npm test` y `npm run test:e2e` antes del build.

```bash
npm test
```

### Tests E2E (Playwright)

Carpeta `e2e/`. Playwright levanta `npm run dev:e2e` (`vite.config.e2e.ts` sustituye `AuthService` por `e2e/stubs/AuthService.e2e.ts`) e intercepta el Doctor BFF con `page.route()` (`e2e/helpers.ts`). El código de producción en `src/services/AuthService.ts` no contiene ramas de test.

| Spec | Flujos |
|------|--------|
| `dashboard.spec.ts` | Dashboard, selección de paciente, navegación a glucosa, aviso sin selección |
| `data-pages.spec.ts` | Glucosa, pasos, analíticas, recomendaciones, botón Volver |
| `auth.spec.ts` | Redirect desde login, usuario en menú |

Primera vez (o en CI limpio):

```bash
npx playwright install chromium
npm run test:e2e          # headless
npm run test:e2e:ui       # interfaz de Playwright (también válido: test:e2e.ui)
npm run test:e2e:headed   # navegador visible sin la UI de Playwright
```

**Modo UI (`test:e2e:ui`):** se abre el *Test Runner* de Playwright, no la app sola. Para ver la webapp:

1. Espera a que arranque `dev:e2e` en el puerto **5174** (barra inferior del runner).
2. Pulsa ▶ en un test (p. ej. `dashboard › carga el dashboard…`).
3. En el panel derecho abre la pestaña **Actions** / **DOM** o el icono de **navegador** (según versión) para ver Chromium durante la ejecución.

Si la pantalla queda en blanco o en login de Keycloak, suele ser porque se reutilizó `npm run dev` (**5173**) en lugar de `dev:e2e` (**5174**).

**Nota:** Los E2E no sustituyen pruebas contra Keycloak/BFF reales; validan flujos de UI con API mockeada. Para staging completo haría falta un entorno docker-compose de test.

## Producción

El `Dockerfile` usa un build multi-stage:

1. **Build**: Node 22 Alpine — `npm install` + `npm run build`
2. **Producción**: Nginx Alpine — sirve los estáticos desde `/usr/share/nginx/html`

La configuración de Nginx (`nginx.conf`) incluye:
- Routing SPA (`try_files $uri $uri/ /index.html`)
- Compresión gzip
- Cache de assets estáticos
- Headers de seguridad

En el entorno de producción, el servicio se levanta como parte del [docker-compose de infraestructura](../../infrastructure/README.md).

## Tipos de datos

### Datos de paciente

| Tipo | Campos clave |
|------|-------------|
| `Patient` | `id`, `name`, `lastName`, `userName`, `email` |
| `Study` | `id`, `name` |
| `PatientStudy` | `id`, `patient`, `study` |

### Datos de mediciones

| Tipo | Campos clave |
|------|-------------|
| `GlucoseData` | `glucose_value`, `measured_at`, `data_type: "glucose"` |
| `GlucoseRoundedData` | `glucose_value`, `measured_at_rounded`, `data_type: "glucose_rounded"` |
| `StepData` | `step_count`, `measured_at`, `data_type: "step"` |

### Analíticas y recomendaciones

| Tipo | Campos clave |
|------|-------------|
| `AnalyticsPoint` | `predicted_value`, `predicted_at` (unión discriminada: `glucose_mean` / `glucose_weight_linear`) |
| `Recommendation` | `predicted_value`, `recommendation_text`, `created_at` |

Todos los tipos están validados con schemas Zod en `src/types/`.
