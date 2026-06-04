import { useQuery } from "@tanstack/react-query";
import type { PatientStudy } from "@/types/StudyPatient";
import { getDoctorPatients } from "../services/DoctorPatientService";
import { useAuth } from "@/provider/useAuth";


const useDoctorPatients = () => {
    const { getToken } = useAuth();

    return useQuery<PatientStudy[], Error>({
        queryKey: ['doctor-patients'],
        queryFn: () => getDoctorPatients(getToken())
    })
}

export default useDoctorPatients;