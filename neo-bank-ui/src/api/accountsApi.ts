import { apiFetch, buildQueryString, fetchHealth } from './client';
import type {
  AccountResponse,
  AccountStatus,
  AccountType,
  CreateAccountRequest,
  HealthResponse,
  PageResult,
  UpdateAccountRequest,
} from '../types/api';

const BASE = '/api/v1/accounts';

export const accountsApi = {
  async list(
    params: {
      userId?: number | '';
      status?: AccountStatus | '';
      type?: AccountType | '';
      page?: number;
      size?: number;
      sortBy?: string;
      sortDir?: 'ASC' | 'DESC';
    } = {}
  ) {
    const qs = buildQueryString({
      userId: params.userId,
      status: params.status,
      type: params.type,
      page: params.page ?? 0,
      size: params.size ?? 10,
      sortBy: params.sortBy ?? 'id',
      sortDir: params.sortDir ?? 'ASC',
    });
    return (await apiFetch<PageResult<AccountResponse>>(`${BASE}${qs}`)).data;
  },

  async getById(id: number) {
    return (await apiFetch<AccountResponse>(`${BASE}/${id}`)).data;
  },

  async getByNumber(accountNumber: string) {
    return (
      await apiFetch<AccountResponse>(`${BASE}/by-number/${encodeURIComponent(accountNumber.trim())}`)
    ).data;
  },

  async create(payload: CreateAccountRequest) {
    return (await apiFetch<AccountResponse>(BASE, {
      method: 'POST',
      body: JSON.stringify(payload),
    })).data;
  },

  async update(id: number, payload: UpdateAccountRequest) {
    return (await apiFetch<AccountResponse>(`${BASE}/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })).data;
  },

  async close(id: number) {
    return (await apiFetch<AccountResponse>(`${BASE}/${id}/close`, { method: 'POST' })).data;
  },

  checkHealth(): Promise<HealthResponse> {
    return fetchHealth('/health/account');
  },
};
