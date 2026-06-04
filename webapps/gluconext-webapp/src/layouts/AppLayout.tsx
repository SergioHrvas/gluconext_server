import { Navigate, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "@/provider/useAuth";
import NavMenu from "@/components/NavMenu";
import { Logo } from "@/components/Logo";
import { ToastContainer } from "react-toastify";


export const AppLayout = () => {
    const { isAuthenticated, isLoading, getUser } = useAuth();
    const user = getUser();
    const location = useLocation();
    const navigate = useNavigate();

    const isDashboardHome =
        location.pathname === "/" || location.pathname === "";

    if (isLoading)
        return (
            <div className="flex h-screen items-center justify-center">
                <p className="text-lg text-gray-500">Cargando...</p>
            </div>
        );
    if (!isAuthenticated)
        return <Navigate to="/login" replace />

    return (
        <div className="flex min-h-screen flex-col">
            <ToastContainer />
            <header className="bg-teal-950 py-5">
            <div className="max-w-screen-2xl mx-auto flex flex-col md:flex-row justify-between items-center">
                <div className="w-72">
                    <Logo/>
                </div>
                <NavMenu
                  name={user?.name ?? ''}
                  surname={user?.surname ?? ''}
                  email={user?.email ?? ''}
                />
            </div>
            </header>
            <main className="mx-auto mt-10 w-full max-w-screen-2xl flex-1 p-4">
                {!isDashboardHome && (
                    <div className="mb-6">
                        <button
                            type="button"
                            onClick={() => navigate("/")}
                            className="cursor-pointer inline-flex items-center gap-2 rounded-xl border border-gray-200 bg-white px-4 py-2.5 text-sm font-medium text-gray-800 shadow-sm ring-1 ring-gray-900/5 transition hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-teal-500/30"
                        >
                            <i className="bi bi-arrow-left" aria-hidden />
                            Volver
                        </button>
                    </div>
                )}
                <Outlet />
            </main>

            <footer className="bg-slate-900 py-5">
            <p className="text-center text-white">Todos los derechos reservados. GlucoNext {new Date().getFullYear()}.</p>
            </footer>
        </div>
    )

}