import api from "@/lib/axios";
import { AnalyticsResponseSchema } from "@/types/Analytics";

export async function getAnalytics(token: string | undefined, patientId: string, studyId: string, startDate: string, endDate: string, analyticsTypes: string[]) {
    try {
        api.defaults.headers.common['Authorization'] = `Bearer ${token}`;
        const body = {
            patientId: patientId,
            studyId: studyId,
            startDate: startDate,
            endDate: endDate,
            analyticsTypes: analyticsTypes,
        }
        const { data } = await api.post('analytics-queries', body);
        const result = AnalyticsResponseSchema.safeParse(data);
        if(!result.success) {
            throw new Error("Failed to parse patient analytics");
        }
        return result.data.analytics;
    } catch {
        throw new Error("Failed to fetch patient analytics");
    }
}