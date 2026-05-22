export interface StatsDepartement {
  departementId: number;
  nomDepartement: string;
  nbEtudiants: number;
  nbSoutenancesPlanifiees: number;
  nbEnseignantsActifs: number;
  tauxAcceptation: number; // 0.0 to 1.0
}
