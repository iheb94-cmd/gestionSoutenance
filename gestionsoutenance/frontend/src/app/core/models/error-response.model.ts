export interface ErrorResponse {
  status: number;
  message: string;
  timestamp: string;
  fieldErrors?: { [key: string]: string };
}
