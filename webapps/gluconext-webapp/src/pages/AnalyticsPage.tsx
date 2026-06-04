import {DateRangeFilterCard} from "@/components/DateRangeFilterCard";
import {
    ANALYTICS_TYPES,
    type AnalyticsTypeCode,
    resolveAnalyticsTypesForRequest,
} from "@/constants/analyticsTypes";
import useAnalytics from "@/hooks/useAnalytics";
import { useMemo, useState, type ChangeEvent } from "react";
import { useParams } from "react-router-dom";
import { LineChart } from "@mui/x-charts";
import { toast } from "react-toastify";
import DateDataListCard from "@/components/DateDataListCard";
import StudyPatientCard from "@/components/StudyPatientCard";
import { formatChartAxisTimestamp } from "@/utils/chartAxisValueFormatter";

function initialRangeISO(): { startDate: string; endDate: string } {
    const end = new Date();
    const start = new Date(end);
    start.setDate(start.getDate() - 7);
    return { startDate: start.toISOString(), endDate: end.toISOString() };
}

export const AnalyticsPage = () => {

    const study = useParams().study;
    const patient = useParams().patient;


    const [{ startDate, endDate }, setDateRange] = useState(initialRangeISO);
    const [analytic, setAnalytic] = useState<AnalyticsTypeCode>("all");

    const analyticsTypesQuery = resolveAnalyticsTypesForRequest(analytic);

    const {data: analytics, isLoading: isLoadingAnalyticsData, isError: isErrorAnalyticsData} 
        = useAnalytics(patient ?? '', study ?? '', startDate, endDate, analyticsTypesQuery);

    const chartPoints = useMemo(() => {
        if (!analytics?.length) return [];
        return [...analytics].sort((a, b) => a.predicted_at - b.predicted_at);
    }, [analytics]);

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

    const handleAnalyticChange = (e: ChangeEvent<HTMLSelectElement>) => {
        setAnalytic(e.target.value as AnalyticsTypeCode);
    };

    return (
        <div className="p-4">
            <DateRangeFilterCard
                idPrefix="analytics"
                ariaLabel="Filtros de analíticas"
                startValue={toDatetimeLocalValue(new Date(startDate))}
                endValue={toDatetimeLocalValue(new Date(endDate))}
                onStartChange={handleStartDateChange}
                onEndChange={handleEndDateChange}
                extraControls={
                    <>
                        <label htmlFor="analytics-type-select" className="block text-sm font-medium text-gray-700">
                            Tipo de analítica
                        </label>
                        <select
                            id="analytics-type-select"
                            value={analytic}
                            onChange={handleAnalyticChange}
                            className="mt-1.5 block w-full rounded-xl border border-gray-200 bg-gray-50/80 px-3 py-2.5 text-sm text-gray-900 shadow-inner transition focus:border-teal-600 focus:bg-white focus:outline-none focus:ring-2 focus:ring-teal-500/20" >
                            {ANALYTICS_TYPES.map((type) => (
                                <option key={type.code} value={type.code}>
                                    {type.name}
                                </option>
                            ))}
                        </select>
                    </>
                }
            />

            <div className="flex flex-col items-center">
                <h2 className="text-xl font-bold mb-4">Analytics</h2>
                <StudyPatientCard studyId={study} patientId={patient} />
                <div className="w-1/4">
                    <div className="rounded-lg bg-gray-100 p-4 px-6 text-center shadow-lg">
                        {(!patient || !study) && <div className="text-gray-500">Selecciona un paciente y un estudio para ver los datos</div>}
                        {isLoadingAnalyticsData && <div>Cargando...</div>}
                        {(isErrorAnalyticsData || !analytics) && <div>Error al cargar los datos</div>}
                        {analytics && (
                            <DateDataListCard dataItems={analytics.map((data) => ({ id: data.id, date: data.predicted_at, data: data.predicted_value.toString() + "mg/dL" }))} />
                        )}
                    </div>
                </div>
            </div>

            {chartPoints.length > 0 ? (
                <div className="flex flex-col items-center">
                <LineChart
                    xAxis={[{tickLabelInterval: () => true, tickLabelStyle: { angle: -45 }, label: "Fecha", position: "bottom", data: chartPoints.map((data) => data.predicted_at), height: 100, valueFormatter: formatChartAxisTimestamp }]}
                    series={[
                        {
                        data: chartPoints.map((data) => data.predicted_value),
                        },
                    ]}
                    
                    
                    height={400}
                    width={800}
                    colors={["teal"]}
                    title="Analíticas"
                    yAxis={[{ label: "Analíticas" }]}      
                            
                />
                </div>
            ) : null}

        </div>
    )
}

