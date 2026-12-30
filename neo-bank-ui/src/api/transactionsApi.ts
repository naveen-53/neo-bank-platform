import { apiFetch, buildQueryString, fetchHealth } from './client';
import type {
  CreateTransactionRequest,
  HealthResponse,
  PageResult,
  TransactionResponse,
  TransactionSearchParams,
  TransactionStatus,
  TransactionSummaryItem,
  TransactionType,
  UpdateTransactionDetailsRequest,
} from '../types/api';

const baseForType = (type: TransactionType) =>
  type === 'DEBIT' ? '/api/v1/debits' : '/api/v1/credits';

export const transactionsApi = {
  async createByType(type: TransactionType, payload: CreateTransactionRequest) {
    return (await apiFetch<TransactionResponse>(baseForType(type), {
      method: 'POST',
      body: JSON.stringify(payload),
    })).data;
  },

  async listByType(
    type: TransactionType,
    params: { accountId?: number | ''; status?: TransactionStatus | ''; page?: number; size?: number } = {}
  ) {
    const qs = buildQueryString({
      accountId: params.accountId,
      status: params.status,
      page: params.page ?? 0,
      size: params.size ?? 10,
      sortBy: 'created_at',
      sortDir: 'DESC',
    });
    return (await apiFetch<PageResult<TransactionResponse>>(`${baseForType(type)}${qs}`)).data;
  },

  async updateByType(type: TransactionType, id: number, payload: UpdateTransactionDetailsRequest) {
    return (await apiFetch<TransactionResponse>(`${baseForType(type)}/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })).data;
  },

  async reverseByType(type: TransactionType, id: number) {
    return (await apiFetch<TransactionResponse>(`${baseForType(type)}/${id}/reverse`, {
      method: 'POST',
    })).data;
  },

  async listAll(page = 0, size = 10) {
    const qs = buildQueryString({ page, size, sortBy: 'created_at', sortDir: 'DESC' });
    return (await apiFetch<PageResult<TransactionResponse>>(`/api/v1/transactions${qs}`)).data;
  },

  async historyByAccount(accountId: number, page = 0, size = 10) {
    const qs = buildQueryString({ page, size, sortBy: 'created_at', sortDir: 'DESC' });
    return (
      await apiFetch<PageResult<TransactionResponse>>(
        `/api/v1/transactions/history/${accountId}${qs}`
      )
    ).data;
  },

  async search(params: TransactionSearchParams = {}) {
    const qs = buildQueryString({
      accountId: params.accountId,
      type: params.type,
      status: params.status,
      referenceNumber: params.referenceNumber,
      keyword: params.keyword,
      minAmount: params.minAmount,
      maxAmount: params.maxAmount,
      page: params.page ?? 0,
      size: params.size ?? 10,
      sortBy: params.sortBy ?? 'created_at',
      sortDir: params.sortDir ?? 'DESC',
    });
    return (await apiFetch<PageResult<TransactionResponse>>(`/api/v1/transactions/search${qs}`)).data;
  },

  async reverse(id: number) {
    return (await apiFetch<TransactionResponse>(`/api/v1/transactions/${id}/reverse`, {
      method: 'POST',
    })).data;
  },

  async getSummary() {
    return (await apiFetch<TransactionSummaryItem[]>('/api/v1/transactions/summary')).data;
  },

  checkHealth(): Promise<HealthResponse> {
    return fetchHealth('/health/transaction');
  },
};
