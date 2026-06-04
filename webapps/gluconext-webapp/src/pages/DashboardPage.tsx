import { DashboardSelectionCard } from "@/components/DashboardSelectionCard";
import useDoctorPatients from "@/hooks/useDoctorPatients";
import usePatientData from "@/hooks/usePatientData";
import { usePatientStore } from "@/stores/patientStore";
import { DataTypes } from "@/types/DataTypes";
import {
    buildDashboardRecentRows,
    dedupePatientStudiesByPatient,
} from "@/utils/dashboardData";
import { formatLocaleDate } from "@/utils/formatDate";
import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import type { Study } from "@/types/StudyPatient";

export const DashboardPage = () => {
    const navigate = useNavigate();

    const {data: dataPatients, isLoading: isLoadingPatients, isError: isErrorPatients} = useDoctorPatients();
    const [studies, setStudies] = useState<Study[]>([]);

    const { selectedPatient, selectedStudy, resetPatient, resetStudy, setPatient, setStudy } = usePatientStore();

    const [{ startDate, endDate }] = useState(() => ({
        startDate: new Date(Date.now() - 1000 * 60 * 30).toISOString(),
        endDate: new Date().toISOString(),
    }));

    const {data: dataPatientData, isLoading: isLoadingPatientData, isError: isErrorPatientData} = usePatientData(selectedPatient?.id ?? '', selectedStudy ?? '', startDate, endDate, ["all"]);
    const lastPatientData = useMemo(
        () => buildDashboardRecentRows(dataPatientData),
        [dataPatientData]
    );
    const uniquePatients = dataPatients
        ? dedupePatientStudiesByPatient(dataPatients)
        : [];
    
    const handleSelectPatient = (patientId: string) => {
        const patient = uniquePatients.find((patientStudy) => patientStudy.patient.id === patientId);
        const dataStudies = dataPatients?.filter((patientStudy) => patientStudy.patient.id === patientId);
        setStudies(dataStudies?.map((study) => study.study) ?? []);

        if (patient) {
            setPatient(patient.patient);
            setStudy(patient.study.id);
        }
        else {
            resetPatient();
            resetStudy();
        }
    }
    
    const handleSelectStudy = (studyId: string) => {
        setStudy(studyId);
    };


    function checkSelectedPatientAndStudy(): boolean {
        if (!selectedPatient || !selectedStudy) {
            toast.error("Selecciona un paciente y un estudio para ver los datos");
            return false;
        }
        return true;
    }
    
    function handleNavigateToGlucoseData(): void {
        if (checkSelectedPatientAndStudy()) {
            navigate(`/glucose-data/${selectedStudy}/${selectedPatient?.id}`);
        }
    }

    function handleNavigateToStepData(): void {
        if (checkSelectedPatientAndStudy()) {
            navigate(`/step-data/${selectedStudy}/${selectedPatient?.id}`);
        }
    }

    function handleNavigateToAnalytics(): void {
        if (checkSelectedPatientAndStudy()) {
            navigate(`/analytics/${selectedStudy}/${selectedPatient?.id}`);
        }
    }

    function handleNavigateToRecommendations(): void {
        if (checkSelectedPatientAndStudy()) {
            navigate(`/recommendations/${selectedStudy}/${selectedPatient?.id}`);
        }
    }

    return (
        <div className="p-4">
            {isLoadingPatients && <div>Cargando...</div>}
            {isErrorPatients && <div>Error al cargar los datos</div>}
            {dataPatients && (
            <DashboardSelectionCard
                uniquePatients={uniquePatients}
                selectedPatient={selectedPatient}
                onSelectPatient={handleSelectPatient}
                studies={studies}
                selectedStudy={selectedStudy}
                onSelectStudy={handleSelectStudy}
                />
            )}

            <div className="flex flex-col items-center">
                <h2 className="text-xl font-bold mb-4">Últimos datos</h2>
                <div className="w-2/5">
                    <div className="bg-gray-100 p-4 rounded-lg shadow-lg px-16">
                        {(!selectedPatient || !selectedStudy) && <div className="text-gray-500">Selecciona un paciente y un estudio para ver los datos</div>}
                        {isLoadingPatientData && <div>Cargando...</div>}
                        {isErrorPatientData && <div>Error al cargar los datos</div>}
                        {lastPatientData && lastPatientData.length > 0 && (
                            <div>{lastPatientData.map((data) => 
                                <div key={data.id} className="flex flex-row items-center gap-4">
                                    <div className="text-sm text-gray-500">
                                        {formatLocaleDate(data.measuredAt)}
                                    </div>
                                    <div className="text-sm text-gray-800">
                                        {data.source === DataTypes.GLUCOSE && (<><i className="bi bi-droplet-fill"/> {data.glucoseValue} mg/dL</>)}
                                        {data.source === DataTypes.STEP && (<><i className="bi bi-person-walking"/> {data.stepCount} pasos</>)}
                                    </div>
                                </div>
                            )}</div>
                        )}
                        {selectedPatient && selectedStudy && dataPatientData && lastPatientData?.length === 0 && <div className="text-gray-500">No hay datos en el período seleccionado</div>}
                    </div>
                </div>
            </div>


            <div className="mt-6 grid grid-cols-2 gap-4">
                <div className="bg-teal-700 hover:bg-teal-900 px-6 rounded-lg py-10 text-center cursor-pointer" onClick={() => handleNavigateToGlucoseData()}>
                        <h2 className="text-lg font-semibold text-white">Resumen de Glucosa</h2>
                    <p className="text-white">Últimos datos de glucosa registrados.</p>
                </div>
                <div className="bg-teal-700 hover:bg-teal-900 px-6 rounded-lg py-10 text-center cursor-pointer" onClick={() => handleNavigateToStepData()}>
                        <h2 className="text-lg font-semibold text-white">Resumen de Actividad Física</h2>
                    <p className="text-white">Últimos datos de actividad física registrados.</p>
                </div>
                <div className="bg-teal-700 hover:bg-teal-900 px-6 rounded-lg py-10 text-center cursor-pointer" onClick={() => handleNavigateToAnalytics()}>
                    <h2 className="text-lg font-semibold text-white">Analíticas Recientes</h2>
                    <p className="text-white">Analíticas recientes.</p>
                </div>
                <div className="bg-teal-700 hover:bg-teal-900 px-6 rounded-lg py-10 text-center cursor-pointer" onClick={() => handleNavigateToRecommendations()}>
                    <h2 className="text-lg font-semibold text-white">Recomendaciones Recientes</h2>
                    <p className="text-white">Recomendaciones basadas en los últimos datos.</p>
                </div>
                
            </div>
    
        </div>
    )
}

