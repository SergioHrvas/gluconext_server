import { useEffect } from "react";
import { useAuth } from "@/provider/useAuth";
import { useNavigate } from "react-router-dom";

export const LoginPage = () => {
  const { isAuthenticated, isLoading, login } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    if (!isLoading) {
      if (isAuthenticated) {
        navigate("/", { replace: true });
      }
    }
  }, [isAuthenticated, isLoading, navigate]);

  if (isLoading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-lg text-gray-500">Cargando...</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-4">
        <img
          src={import.meta.env.BASE_URL + 'gluconext-logo2.png'}
          alt="GlucoNext Logo"
          className="h-64 w-64"
        />
        <div className="w-full max-w-xs"> 
          <button
            onClick={login}
            className="rounded-lg bg-teal-700 px-6 py-2 w-full text-white hover:bg-teal-800 cursor-pointer"
          >
            Iniciar sesión
          </button>
        </div>
      </div>
    );
  }
}