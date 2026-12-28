import { Pipe, PipeTransform } from '@angular/core';

const LABELS: Record<string, string> = {
  ADMIN: 'Administrateur',
  MANAGER: 'Manager',
  SELLER: 'Vendeur',
  WAREHOUSE: 'Entrepôt',
  STORE: 'Magasin',
  PURCHASE_RECEIPT: 'Réception',
  SALE: 'Vente',
  TRANSFER: 'Transfert',
  PURCHASE_ORDER: 'Commande',
  TRANSFER_OUT: 'Transfert sortant',
  TRANSFER_IN: 'Transfert entrant',
  LOSS: 'Perte',
  ADJUSTMENT: 'Ajustement',
  RETURN: 'Retour',
  REQUESTED: 'Demandé',
  APPROVED: 'Approuvé',
  SHIPPED: 'Expédié',
  RECEIVED: 'Reçu',
  REJECTED: 'Rejeté',
  CANCELLED: 'Annulé',
  DRAFT: 'Brouillon',
  SENT: 'Envoyée',
  PARTIALLY_RECEIVED: 'Reçue en partie',
};

/** French label of an API code. */
@Pipe({ name: 'label' })
export class LabelPipe implements PipeTransform {
  transform(code: string): string {
    return LABELS[code] ?? code;
  }
}
