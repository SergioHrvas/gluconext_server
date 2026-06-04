import { z } from "zod";
import api from "@/lib/axios";

import { DataArraySchema } from "@/types/Data";
    
const ResponseSchema = z.object({
    data: DataArraySchema
});

export async function getPatientData(token: string | undefined, patientId: string, studyId: string, startDate: string, endDate: string, dataTypes: string[]) {
    try {
        api.defaults.headers.common['Authorization'] = `Bearer ${token}`;
        const body = {
            patientId: patientId,
            studyId: studyId,
            startDate: startDate,
            endDate: endDate,
            dataTypes: dataTypes,
        }
        const { data } = await api.post('data-queries', body);
        const result = ResponseSchema.safeParse(data);
        if(!result.success) {
            throw new Error("Failed to parse patient data");
        }
        return result.data.data;
    } catch {
        throw new Error("Failed to fetch patient data");
    }
}