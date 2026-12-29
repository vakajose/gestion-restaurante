import { AccessDecision, AttendanceLogDto } from './gym.models';
import { StaffSettlementBatchDto } from './compensation.models';
import {
  InventoryItemNature,
  InventoryLotStatus,
  MovementReason,
  StockBalanceDto,
} from './inventory.models';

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

export interface CoachSummaryRowDto {
  coachId: string;
  coachName: string;
  specialty?: string | null;
  appliedModeLabel?: string | null;
  entriesCount: number;
  shiftsCoveredCount: number;
  hoursWorked: number;
  validAttendancesCount: number;
  grossAmount: number;
  totalCommission: number;
  pendingCommission: number;
  paidCommission: number;
}

export interface CoachCommissionsReportDto {
  fromDate: string;
  toDate: string;
  totalEntries: number;
  totalGrossAmount: number;
  totalCommissionAmount: number;
  pendingCommissionAmount: number;
  paidCommissionAmount: number;
  byCoach: CoachSummaryRowDto[];
  entries: StaffSettlementBatchDto[];
}

export interface NatureValuationSummaryDto {
  itemNature: InventoryItemNature | null;
  itemsCount: number;
  totalValue: number;
}

export interface CategoryValuationSummaryDto {
  categoryId: string | null;
  categoryName: string;
  itemsCount: number;
  totalValue: number;
}

export interface StockReportDto {
  branchId?: string | null;
  totalItems: number;
  healthyCount: number;
  lowStockCount: number;
  outOfStockCount: number;
  totalInventoryValue: number;
  items: StockBalanceDto[];
  consolidated?: boolean;
  byNature?: NatureValuationSummaryDto[];
  byCategory?: CategoryValuationSummaryDto[];
}

export interface StockReportFilterParams {
  branchId?: string | null;
  categoryId?: string | null;
  itemNature?: InventoryItemNature | '' | null;
  lowStockOnly?: boolean;
  consolidated?: boolean;
}

export interface InventoryLotReportRowDto {
  lotId: string;
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  categoryName?: string | null;
  itemNature?: InventoryItemNature | null;
  unit: string;
  lotCode: string;
  receivedDate: string;
  expirationDate?: string | null;
  daysToExpiration?: number | null;
  expirySemaphore: 'EXPIRED' | 'WARNING' | 'OK' | 'NO_EXPIRY' | string;
  currentQuantity: number;
  lotUnitCost: number;
  wacUnitCost: number;
  lotTotalValue: number;
  wacTotalValue: number;
  status: InventoryLotStatus;
}

export interface InventoryLotReportDto {
  branchId?: string | null;
  totalActiveLots: number;
  expiredLotsCount: number;
  expiredValue: number;
  expiringSoonCount: number;
  expiringSoonValue: number;
  totalLotValuation: number;
  totalWacValuation: number;
  lots: InventoryLotReportRowDto[];
}

export interface InventoryLotReportFilterParams {
  branchId?: string | null;
  categoryId?: string | null;
  itemNature?: InventoryItemNature | '' | null;
  status?: InventoryLotStatus | '' | null;
  expiringWithinDays?: number | null;
  expiredOnly?: boolean;
}

export interface InventoryMovementReportRowDto {
  movementId: string;
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  categoryName?: string | null;
  itemNature?: InventoryItemNature | null;
  unit: string;
  lotId?: string | null;
  lotCode?: string | null;
  movementType: string;
  movementReason?: string | null;
  quantity: number;
  unitCost: number;
  totalCost: number;
  balanceQuantity: number;
  referenceId?: string | null;
  notes?: string | null;
  movementDate: string;
  createdBy?: string | null;
}

export interface InventoryMovementReportDto {
  branchId?: string | null;
  fromInclusive: string;
  toExclusive: string;
  purchasesTotalValue: number;
  posSalesTotalValue: number;
  operationalConsumptionTotalValue: number;
  wasteAndExpiredTotalValue: number;
  countAdjustmentNetValue: number;
  otherTotalValue: number;
  movements: InventoryMovementReportRowDto[];
}

export interface InventoryMovementReportFilterParams {
  branchId?: string | null;
  from?: string | null;
  to?: string | null;
  categoryId?: string | null;
  itemNature?: InventoryItemNature | '' | null;
  movementType?: string | null;
  movementReason?: MovementReason | '' | null;
}
