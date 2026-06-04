import { useAuth } from "@/provider/useAuth";
import { getPatientData } from "@/services/PatientDataService";
import type { DataArray } from "@/types/Data";
import { useQuery } from "@tanstack/react-query";

const usePatientData = (patientId: string, studyId: string, startDate: string, endDate: string, dataTypes: string[]) => {
    const { getToken } = useAuth();
    
    return useQuery<DataArray, Error>({
        queryKey: ['patient-data', patientId, studyId, startDate, endDate, dataTypes],
        queryFn: () => getPatientData(getToken(), patientId, studyId, startDate, endDate, dataTypes),
        enabled: !!patientId && !!studyId
    })
}

export default usePatientData;