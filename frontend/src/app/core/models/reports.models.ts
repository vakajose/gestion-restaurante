import { AccessDecision, AttendanceLogDto } from './gym.models';
import { CoachCommissionEntryDto, CoachSettlementSummaryDto } from './coaches.models';
import { StockBalanceDto } from './inventory.models';

export interface AccessReportFilterParams {
  customerId?: string | null;
  fromHour?: number | null;
  toHour?: number | null;
  decision?: AccessDecision | null;
}

export interface DailyAccessPointDto {
  date: string;
  total: number;
  granted: number;
  grace: number;
  denied: number;
}

export interface HourlyAccessPointDto {
  hour: number;
  count: number;
}

export interface AccessReportDto {
  fromDate: string;
  toDate: string;
  timezone: string;
  totalCheckIns: number;
  grantedCount: number;
  graceCount: number;
  deniedCount: number;
  offlineCount: number;
  uniqueMembers: number;
  dailySeries: DailyAccessPointDto[];
  hourlyDistribution: HourlyAccessPointDto[];
  recentLogs: AttendanceLogDto[];
}

export interface CoachCommissionsReportDto {
  fromDate: string;
  toDate: string;
  totalEntries: number;
  totalGrossAmount: number;
  totalCommissionAmount: number;
  pendingCommissionAmount: number;
  paidCommissionAmount: number;
  byCoach: CoachSettlementSummaryDto[];
  entries: CoachCommissionEntryDto[];
}

export interface StockReportDto {
  branchId?: string | null;
  totalItems: number;
  healthyCount: number;
  lowStockCount: number;
  outOfStockCount: number;
  totalInventoryValue: number;
  items: StockBalanceDto[];
}
