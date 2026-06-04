import type { Patient, Study } from "@/types/StudyPatient";
import { useMemo, useRef, useState } from "react";

type PatientWithContext = { patient: Patient };

function displayName(p: Patient): string {
    const n = `${p.name} ${p.lastName}`.trim();
    return n || p.id;
}

export type DashboardSelectionCardProps = {
    uniquePatients: PatientWithContext[];
    selectedPatient: Patient | null;
    onSelectPatient: (patientId: string) => void;
    studies: Study[];
    selectedStudy: string;
    onSelectStudy: (studyId: string) => void;
    isLoadingPatients?: boolean;
};

export function DashboardSelectionCard({
    uniquePatients,
    selectedPatient,
    onSelectPatient,
    studies,
    selectedStudy,
    onSelectStudy,
    isLoadingPatients,
}: DashboardSelectionCardProps) {
    const [searchText, setSearchText] = useState("");
    const [listOpen, setListOpen] = useState(false);
    const [prevSelectedPatientId, setPrevSelectedPatientId] = useState<string | null>(
        selectedPatient?.id ?? null,
    );
    const blurTimeout = useRef<ReturnType<typeof setTimeout> | null>(null);
    const containerRef = useRef<HTMLDivElement>(null);

    const selectedPatientId = selectedPatient?.id ?? null;
    if (selectedPatientId !== prevSelectedPatientId) {
        setPrevSelectedPatientId(selectedPatientId);
        setSearchText(selectedPatient ? displayName(selectedPatient) : "");
    }

    const filteredPatients = useMemo(() => {
        const q = searchText.toLowerCase().trim();
        if (!q) return uniquePatients;
        return uniquePatients.filter((row) => {
            const p = row.patient;
            const haystack =
                `${p.name} ${p.lastName} ${p.userName} ${p.email} ${p.id}`.toLowerCase();
            return haystack.includes(q);
        });
    }, [uniquePatients, searchText]);

    const handleSearchTextChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setSearchText(e.target.value);
        if (e.target.value.length > 2) {
            setListOpen(true);
        } else {
            setListOpen(false);
        }
    }

    const handleFocus = () => {
        cancelCloseList();
        if (searchText.length > 2) {
            setListOpen(true);
        } else {
            setListOpen(false);
        }
    }

    const scheduleCloseList = () => {
        blurTimeout.current = setTimeout(() => setListOpen(false), 150);
    };

    const cancelCloseList = () => {
        if (blurTimeout.current) {
            clearTimeout(blurTimeout.current);
            blurTimeout.current = null;
        }
    };

    const pickPatient = (row: PatientWithContext) => {
        cancelCloseList();
        setSearchText(displayName(row.patient));
        setListOpen(false);
        onSelectPatient(row.patient.id);
    };

    return (
        <section
            aria-label="Selección de paciente y estudio"
            className="mb-10 rounded-2xl border border-gray-200/90 bg-white p-5 shadow-sm ring-1 ring-gray-900/5 sm:p-6"
        >
            <div className="mb-5 flex items-center gap-2 border-b border-gray-100 pb-3">
                <i className="bi bi-person-lines-fill text-lg text-teal-700" aria-hidden />
                <h3 className="text-sm font-semibold tracking-wide text-gray-800">
                    Paciente y estudio
                </h3>
                {isLoadingPatients && (
                    <span className="text-xs text-gray-400">Cargando pacientes…</span>
                )}
            </div>

            <div className="grid gap-6 lg:grid-cols-2 lg:items-end">
                <div ref={containerRef} className="relative min-w-0">
                    <label
                        htmlFor="dashboard-patient-search"
                        className="block text-sm font-medium text-gray-700"
                    >
                        Paciente
                    </label>
                    <input
                        id="dashboard-patient-search"
                        type="text"
                        autoComplete="off"
                        placeholder="Escribe nombre, apellido o usuario…"
                        value={searchText}
                        onChange={handleSearchTextChange}
                        onFocus={handleFocus}
                        onBlur={scheduleCloseList}
                        className="mt-1.5 block w-full rounded-xl border border-gray-200 bg-gray-50/80 px-3 py-2.5 text-sm text-gray-900 shadow-inner transition focus:border-teal-600 focus:bg-white focus:outline-none focus:ring-2 focus:ring-teal-500/20"
                        aria-expanded={listOpen}
                        aria-controls="dashboard-patient-listbox"
                        aria-autocomplete="list"
                        role="combobox"
                    />

                    {listOpen && (
                        <ul
                            id="dashboard-patient-listbox"
                            role="listbox"
                            className="absolute z-30 mt-1 max-h-60 w-full overflow-auto rounded-xl border border-gray-200 bg-white py-1 shadow-lg ring-1 ring-black/5"
                            onMouseEnter={cancelCloseList}
                            onMouseLeave={scheduleCloseList}
                        >
                            {filteredPatients.length === 0 ? (
                                <li className="px-3 py-2 text-sm text-gray-500">
                                    No hay coincidencias
                                </li>
                            ) : (
                                filteredPatients.map((row) => (
                                    <li key={row.patient.id} role="option">
                                        <button
                                            type="button"
                                            className="w-full px-3 py-2.5 text-left text-sm text-gray-900 hover:bg-teal-50 focus:bg-teal-50 focus:outline-none"
                                            onMouseDown={(e) => {
                                                e.preventDefault();
                                                pickPatient(row);
                                            }}
                                        >
                                            <span className="font-medium">
                                                {displayName(row.patient)}
                                            </span>
                                        </button>
                                    </li>
                                ))
                            )}
                        </ul>
                    )}
                </div>

                <div className="min-w-0">
                    <label
                        htmlFor="dashboard-study-select"
                        className="block text-sm font-medium text-gray-700"
                    >
                        Estudio
                    </label>
                    <select
                        id="dashboard-study-select"
                        value={selectedStudy}
                        onChange={(e) => onSelectStudy(e.target.value)}
                        className="mt-1.5 block w-full rounded-xl border border-gray-200 bg-gray-50/80 px-3 py-2.5 text-sm text-gray-900 shadow-inner transition focus:border-teal-600 focus:bg-white focus:outline-none focus:ring-2 focus:ring-teal-500/20"
                    >
                        <option value="">Selecciona un estudio</option>
                        {studies.map((study) => (
                            <option key={study.id} value={study.id}>
                                {study.name}
                            </option>
                        ))}
                    </select>
                </div>
            </div>
        </section>
    );
}
