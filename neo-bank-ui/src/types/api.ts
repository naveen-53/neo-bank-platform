export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface PageResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type UserStatus = 'ACTIVE' | 'INACTIVE';

export interface UserResponse {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  address: string | null;
  status: UserStatus;
  createdAt: string;
  updatedAt: string;
}

export interface CreateUserRequest {
  fullName: string;
  email: string;
  phone?: string;
  address?: string;
}

export interface UpdateUserRequest {
  fullName: string;
  email: string;
  phone?: string;
  address?: string;
  status?: UserStatus;
}

export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';
export type AccountType = 'SAVINGS' | 'CHECKING';

export interface AccountResponse {
  id: number;
  userId: number;
  ownerName: string;
  ownerEmail: string;
  accountNumber: string;
  accountType: AccountType;
  status: AccountStatus;
  balance: number;
  currency: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateAccountRequest {
  userId: number;
  accountType: AccountType;
  initialBalance?: number;
  currency?: string;
}

export interface UpdateAccountRequest {
  accountType: AccountType;
  status: AccountStatus;
  currency?: string;
}

export type TransactionType = 'DEBIT' | 'CREDIT';
export type TransactionStatus = 'COMPLETED' | 'REVERSED' | 'FAILED';

export interface TransactionResponse {
  id: number;
  accountId: number;
  transactionType: TransactionType;
  amount: number;
  currency: string;
  balanceBefore: number;
  balanceAfter: number;
  referenceNumber: string;
  description: string;
  status: TransactionStatus;
  failureReason: string | null;
  originalTransactionId: number | null;
  reversedById: number | null;
  reversedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateTransactionRequest {
  accountId: number;
  amount: number;
  currency?: string;
  referenceNumber?: string;
  description?: string;
}

export interface UpdateTransactionDetailsRequest {
  description: string;
  referenceNumber?: string;
}

export interface TransactionSummaryItem {
  transactionType: string;
  status: string;
  transactionCount: number;
  totalAmount: number;
}

export interface HealthResponse {
  status: 'UP' | 'DOWN' | 'UNKNOWN';
}

export interface TransactionSearchParams {
  accountId?: number | '';
  type?: TransactionType | '';
  status?: TransactionStatus | '';
  referenceNumber?: string;
  keyword?: string;
  minAmount?: string;
  maxAmount?: string;
  page?: number;
  size?: number;
  sortBy?: string;
  sortDir?: 'ASC' | 'DESC';
}
