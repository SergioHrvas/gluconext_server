import { PatientsStudySchema } from "@/types/StudyPatient";
import api from "@/lib/axios";


export async function getDoctorPatients(token: string | undefined) {
  try {
    api.defaults.headers.common['Authorization'] = `Bearer ${token}`;
    const { data } = await api.get("/my-patients");

    const result = PatientsStudySchema.safeParse(data);
    if(result.success) {
        return result.data;
    } else{
      throw new Error("Failed to fetch doctor patients");
    }
    
  } catch {
    throw new Error("Failed to fetch doctor patients");
  }
}