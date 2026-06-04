import {DateRangeFilterCard} from "@/components/DateRangeFilterCard";
import {
    GLUCOSE_DATA_FILTER_OPTIONS,
    type GlucoseDataFilterCode,
    resolveGlucoseDataTypesForRequest,
} from "@/constants/glucoseDataTypes";
import usePatientData from "@/hooks/usePatientData";
import type { GlucoseData, GlucoseRoundedData } from "@/types/Data";
import {
    glucosePointTime,
    initialRangeISO,
    isGlucoseSeriesPoint,
} from "@/utils/glucoseData";
import { useMemo, useState, type ChangeEvent } from "react";
import { useParams } from "react-router-dom";
import { LineChart } from "@mui/x-charts";
import { toast } from "react-toastify";
import DateDataListCard from "@/components/DateDataListCard";
import StudyPatientCard from "@/components/StudyPatientCard";
import { formatChartAxisTimestamp } from "@/utils/chartAxisValueFormatter";

export const GlucoseDataPage = () => {

    const study = useParams().study;
    const patient = useParams().patient;

    const [{ startDate, endDate }, setDateRange] = useState(initialRangeISO);
    const [glucoseDataKind, setGlucoseDataKind] =
        useState<GlucoseDataFilterCode>("all");

    const dataTypesQuery = resolveGlucoseDataTypesForRequest(glucoseDataKind);

    const {data: dataPatientData, isLoading: isLoadingPatientData, isError: isErrorPatientData} 
        = usePatientData(patient ?? '', study ?? '', startDate, endDate, dataTypesQuery);

    const lastPatientData = useMemo((): (GlucoseData | GlucoseRoundedData)[] => {
        if (!dataPatientData) return [];
        return dataPatientData.filter(isGlucoseSeriesPoint);
    }, [dataPatientData]);

    const last10PatientData = useMemo((): (GlucoseData | GlucoseRoundedData)[] => {
        if (!lastPatientData.length) return [];
        return [...lastPatientData]
            .sort((a, b) => glucosePointTime(b) - glucosePointTime(a))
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

    const handleGlucoseKindChange = (e: ChangeEvent<HTMLSelectElement>) => {
        setGlucoseDataKind(e.target.value as GlucoseDataFilterCode);
    };

    return (
        <div className="p-4">
            <DateRangeFilterCard
                idPrefix="glucose-data"
                ariaLabel="Filtros por rango de fechas — glucosa"
                startValue={toDatetimeLocalValue(new Date(startDate))}
                endValue={toDatetimeLocalValue(new Date(endDate))}
                onStartChange={handleStartDateChange}
                onEndChange={handleEndDateChange}
                extraControls={
                    <>
                        <label htmlFor="glucose-data-type-select" className="block text-sm font-medium text-gray-700" >
                            Tipo de glucosa
                        </label>
                        <select
                            id="glucose-data-type-select"
                            value={glucoseDataKind}
                            onChange={handleGlucoseKindChange}
                            className="mt-1.5 block w-full rounded-xl border border-gray-200 bg-gray-50/80 px-3 py-2.5 text-sm text-gray-900 shadow-inner transition focus:border-teal-600 focus:bg-white focus:outline-none focus:ring-2 focus:ring-teal-500/20" >
                            {GLUCOSE_DATA_FILTER_OPTIONS.map((opt) => (
                                <option key={opt.code} value={opt.code}>
                                    {opt.name}
                                </option>
                            ))}
                        </select>
                    </>
                }
            />
            <div className="flex flex-col items-center">
                <h2 className="text-xl font-bold mb-4">Datos de glucosa</h2>
                <StudyPatientCard studyId={study} patientId={patient} />
                <div className="w-1/4">
                    <div className="bg-gray-100 p-4 rounded-lg shadow-lg px-16 text-center">
                        {(!patient || !study) && <div className="text-gray-500">Selecciona un paciente y un estudio para ver los datos</div>}
                        {isLoadingPatientData && <div>Cargando...</div>}
                        {(isErrorPatientData || !last10PatientData) && <div>Error al cargar los datos</div>}
                        {last10PatientData && (
                            <DateDataListCard dataItems={last10PatientData.map((data) => ({ id: data.id, date: glucosePointTime(data), data: data.glucose_value.toString().concat(" ").concat(data.unit) }))} />
                        )}
                    </div>
                </div>
            </div>
        
            <div className="flex flex-col items-center">
            <LineChart
                xAxis={[{tickLabelInterval: () => true, tickLabelStyle: { angle: -45 }, label: "Fecha", position: "bottom", data: [...lastPatientData].sort((a, b) => glucosePointTime(a) - glucosePointTime(b)).map((data) => glucosePointTime(data)), height: 100, valueFormatter: formatChartAxisTimestamp }]}
                series={[
                    {
                    data: [...lastPatientData].sort((a, b) => glucosePointTime(a) - glucosePointTime(b)).map((data) => data.glucose_value),
                    },
                ]}
                
                
                height={400}
                width={800}
                colors={["teal"]}
                title="Glucosa"
                yAxis={[{ label: "mg/dL" }]}      
                         
            />

            </div>

        </div>
    )
}

