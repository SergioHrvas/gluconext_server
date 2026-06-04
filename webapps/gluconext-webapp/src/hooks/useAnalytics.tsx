import { useAuth } from "@/provider/useAuth";
import { getAnalytics } from "@/services/PatientAnalyticsService";
import type { AnalyticsArray } from "@/types/Analytics";
import { useQuery } from "@tanstack/react-query";

const useAnalytics = (patientId: string, studyId: string, startDate: string, endDate: string, analyticsTypes: string[]) => {
    const { getToken } = useAuth();
    
    return useQuery<AnalyticsArray, Error>({
        queryKey: ['analytics', patientId, studyId, startDate, endDate, analyticsTypes],
        queryFn: () => getAnalytics(getToken(), patientId, studyId, startDate, endDate, analyticsTypes),
        enabled: !!patientId && !!studyId
    })
}

export default useAnalytics;