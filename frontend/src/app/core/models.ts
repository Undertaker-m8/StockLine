export type Role = 'ADMIN' | 'MANAGER' | 'SELLER';

export interface User {
  id: number;
  email: string;
  role: Role;
  locationId: number | null;
}

export interface Session {
  token: string;
  expiresAt: string;
  user: User;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiError {
  code: string;
  message: string;
  details: Record<string, unknown>;
}

export interface Location {
  id: number;
  code: string;
  name: string;
  type: 'WAREHOUSE' | 'STORE';
  address: string | null;
  active: boolean;
}

export interface Account extends User {
  active: boolean;
}

export interface Product {
  id: number;
  sku: string;
  name: string;
  category: string | null;
  unitPriceMinor: number;
  currency: string;
  reorderThreshold: number;
  active: boolean;
}

export interface StockLine {
  productId: number;
  sku: string;
  productName: string;
  locationId: number;
  locationName: string;
  quantity: number;
  reorderThreshold: number;
}

export interface Movement {
  id: number;
  sku: string;
  productName: string;
  locationName: string;
  type: string;
  quantityDelta: number;
  referenceType: string | null;
  referenceId: number | null;
  occurredAt: string;
  actorEmail: string | null;
  note: string | null;
}

export interface Sale {
  id: number;
  locationId: number;
  totalMinor: number;
  currency: string;
  createdAt: string;
  lines: { productId: number; sku: string; productName: string; quantity: number; unitPriceMinor: number }[];
}

export type TransferStatus = 'REQUESTED' | 'APPROVED' | 'SHIPPED' | 'RECEIVED' | 'REJECTED' | 'CANCELLED';

export interface TransferLine {
  productId: number;
  sku: string;
  productName: string;
  quantityRequested: number;
  quantityShipped: number;
  quantityReceived: number;
}

export interface Transfer {
  id: number;
  fromLocationId: number;
  toLocationId: number;
  status: TransferStatus;
  createdAt: string;
  shippedAt: string | null;
  receivedAt: string | null;
  lines: TransferLine[];
}

export interface Supplier {
  id: number;
  name: string;
  contact: string | null;
}

export interface PurchaseOrder {
  id: number;
  supplierName: string;
  locationId: number;
  status: 'DRAFT' | 'SENT' | 'PARTIALLY_RECEIVED' | 'RECEIVED' | 'CANCELLED';
  orderedAt: string;
  lines: {
    productId: number;
    sku: string;
    productName: string;
    quantityOrdered: number;
    quantityReceived: number;
    unitCostMinor: number;
    currency: string;
  }[];
}

export interface TopProduct {
  sku: string;
  name: string;
  qty: number;
  revenueMinor: number;
  currency: string;
}

export interface Evolution {
  sku: string;
  name: string;
  prevQty: number;
  currentQty: number;
  changePct: number;
  stockoutDays: number;
}

export interface Report {
  id: number;
  locationId: number | null;
  generatedAt: string;
  payload: {
    periodStart: string;
    periodEnd: string;
    topProducts: TopProduct[];
    previousTopEvolution: Evolution[];
    newEntrants: TopProduct[];
    lowStock: { sku: string; name: string; location: string; quantity: number; threshold: number }[];
  };
}
