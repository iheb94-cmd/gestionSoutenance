export type StatutDemande = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';

export interface DemandeEncadrement {
  id: number;
  etudiantId: number;
  enseignantId: number;
  nomBinome1: string;
  nomBinome2?: string;
  titreProjet: string;
  descriptionProjet?: string;
  photoUrl?: string;
  lettreMotivationUrl?: string;
  statut: StatutDemande;
  createdAt: string; // ISO date string
}

export interface DemandeEncadrementRequest {
  enseignantId: number;
  nomBinome1: string;
  nomBinome2?: string;
  titreProjet: string;
  descriptionProjet?: string;
  photoUrl?: string;
  lettreMotivationUrl?: string;
}
