import { DateRangeFilterCard } from "@/components/DateRangeFilterCard";
import usePatientData from "@/hooks/usePatientData";
import type { DataPoint, StepData } from "@/types/Data";
import { useMemo, useState, type ChangeEvent } from "react";
import { useParams } from "react-router-dom";
import { LineChart } from "@mui/x-charts";
import { toast } from "react-toastify";
import DateDataListCard from "@/components/DateDataListCard";
import StudyPatientCard from "@/components/StudyPatientCard";
import { formatChartAxisTimestamp } from "@/utils/chartAxisValueFormatter";

function isStepPoint(p: DataPoint): p is StepData {
    return p.data_type === "step";
}

function initialRangeISO(): { startDate: string; endDate: string } {
    const end = new Date();
    const start = new Date(end);
    start.setDate(start.getDate() - 7);
    return { startDate: start.toISOString(), endDate: end.toISOString() };
}

export const StepDataPage = () => {

    const study = useParams().study;
    const patient = useParams().patient;

    const [{ startDate, endDate }, setDateRange] = useState(initialRangeISO);

    const {data: dataPatientData, isLoading: isLoadingPatientData, isError: isErrorPatientData} 
        = usePatientData(patient ?? '', study ?? '', startDate, endDate, ["step"]);

    const lastPatientData = useMemo((): StepData[] => {
        if (!dataPatientData) return [];
        return dataPatientData.filter(isStepPoint);
    }, [dataPatientData]);

    const last10PatientData = useMemo((): StepData[] => {
        if (!lastPatientData.length) return [];
        return [...lastPatientData]
            .sort((a, b) => b.measured_at - a.measured_at)
            .slice(0, 10);
    }, [lastPatientData]);
    
    function toDatetimeLocalValue(d: Date) {
        const y = d.getFullYear();
        const m = String(d.getMonth() + 1).padStart(2, "0");
        const day = String(d.getDate()).padStart(2, "0");
        const h = String(d.getHours()).padStart(2, "0");
        const min = String(d.getMinutes()).padStart(2, "0");
        return `${y}-${m}-${day}T${h}:${min}`;
      }
      
    const handleStartDateChange = (e: ChangeEvent<HTMLInputElement>) => {
        if ( e.target.value === '') {
            setDateRange((r) => ({ ...r, startDate: initialRangeISO().startDate }));
            return;
        }
        if (new Date(e.target.value) > new Date(endDate)) {
            toast.error("La fecha de inicio no puede ser mayor que la fecha de fin");
            return;
        }
        setDateRange((r) => ({ ...r, startDate: new Date(e.target.value).toISOString() }));
    }

    const handleEndDateChange = (e: ChangeEvent<HTMLInputElement>) => {
        if ( e.target.value === '') {
            setDateRange((r) => ({ ...r, endDate: initialRangeISO().endDate }));
            return;
        }
        if (new Date(e.target.value) < new Date(startDate)) {
            toast.error("La fecha de fin no puede ser menor que la fecha de inicio");
            return;
        }
        setDateRange((r) => ({ ...r, endDate: new Date(e.target.value).toISOString() }));
    }

    return (
        <div className="p-4">
            <DateRangeFilterCard
                idPrefix="step-data"
                ariaLabel="Filtros por rango de fechas — pasos"
                startValue={toDatetimeLocalValue(new Date(startDate))}
                endValue={toDatetimeLocalValue(new Date(endDate))}
                onStartChange={handleStartDateChange}
                onEndChange={handleEndDateChange}
            />
            <div className="flex flex-col items-center">
                <h2 className="text-xl font-bold mb-4">Datos de pasos</h2>
                <StudyPatientCard studyId={study} patientId={patient} />
                <div className="w-1/4">
                    <div className="bg-gray-100 p-4 rounded-lg shadow-lg px-16 text-center">
                        {(!patient || !study) && <div className="text-gray-500">Selecciona un paciente y un estudio para ver los datos</div>}
                        {isLoadingPatientData && <div>Cargando...</div>}
                        {(isErrorPatientData || !last10PatientData) && <div>Error al cargar los datos</div>}
                        {last10PatientData && (
                            <DateDataListCard dataItems={last10PatientData.map((data) => ({ id: data.id, date: data.measured_at, data: data.step_count.toString().concat(" ").concat(data.unit)}))} />
                        )}
                    </div>
                </div>
            </div>
        
            <div className="flex flex-col items-center">
            <LineChart
                xAxis={[{tickLabelInterval: () => true, tickLabelStyle: { angle: -45 }, label: "Fecha", position: "bottom", data: [...lastPatientData].sort((a, b) => a.measured_at - b.measured_at).map((data) => data.measured_at), height: 100, valueFormatter: formatChartAxisTimestamp }]}
                series={[
                    {
                    data: [...lastPatientData].sort((a, b) => a.measured_at - b.measured_at).map((data) => data.step_count),
                    },
                ]}
                
                
                height={400}
                width={800}
                colors={["teal"]}
                title="Pasos"
                yAxis={[{ label: "Pasos" }]}      
                         
            />

            </div>

        </div>
    )
}

