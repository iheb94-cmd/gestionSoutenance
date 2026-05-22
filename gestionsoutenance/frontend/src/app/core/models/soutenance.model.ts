export type TypeSoutenance = 'TECHNIQUE' | 'FINALE';

export interface Soutenance {
  id: number;
  type: TypeSoutenance;
  dateSoutenance: string; // ISO date string
  heureDebut: string; // HH:mm
  heureFin: string; // HH:mm
  salle: string;
  nomEtudiant: string;
  titreProjet: string;
  nomRapporteur: string;
  nomPresidentJury: string;
  nomEncadrant: string;
}
