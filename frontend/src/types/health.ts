
export type ServiceStatus = "UP" | "DOWN";

export interface HealthResponse {
  status: ServiceStatus;
  service: string;
  database: ServiceStatus;
  postgisVersion: string;
  timestamp: string;
}
