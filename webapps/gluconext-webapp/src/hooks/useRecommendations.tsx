import { useAuth } from "@/provider/useAuth";
import { getRecommendations } from "@/services/PatientRecommendationService";
import type { Recommendation } from "@/types/Recommendation";
import { useQuery } from "@tanstack/react-query";

const useRecommendations = (patientId: string, studyId: string, startDate: string, endDate: string) => {
    const { getToken } = useAuth();
    
    return useQuery<Recommendation[], Error>({
        queryKey: ['recommendations', patientId, studyId, startDate, endDate],
        queryFn: () => getRecommendations(getToken(), patientId, studyId, startDate, endDate),
        enabled: !!patientId && !!studyId
    })
}

export default useRecommendations;