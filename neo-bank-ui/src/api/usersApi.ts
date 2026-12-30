import { apiFetch, buildQueryString } from './client';
import type {
  CreateUserRequest,
  PageResult,
  UpdateUserRequest,
  UserResponse,
  UserStatus,
} from '../types/api';

const BASE = '/api/v1/users';

export const usersApi = {
  async list(params: { search?: string; status?: UserStatus | ''; page?: number; size?: number } = {}) {
    const qs = buildQueryString({
      search: params.search,
      status: params.status,
      page: params.page ?? 0,
      size: params.size ?? 10,
      sortBy: 'id',
      sortDir: 'ASC',
    });
    return (await apiFetch<PageResult<UserResponse>>(`${BASE}${qs}`)).data;
  },

  async getById(id: number) {
    return (await apiFetch<UserResponse>(`${BASE}/${id}`)).data;
  },

  async create(payload: CreateUserRequest) {
    return (await apiFetch<UserResponse>(BASE, {
      method: 'POST',
      body: JSON.stringify(payload),
    })).data;
  },

  async update(id: number, payload: UpdateUserRequest) {
    return (await apiFetch<UserResponse>(`${BASE}/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })).data;
  },

  async remove(id: number) {
    await apiFetch<void>(`${BASE}/${id}`, { method: 'DELETE' });
  },
};
