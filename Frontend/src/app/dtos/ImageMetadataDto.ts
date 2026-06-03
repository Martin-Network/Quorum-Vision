export interface ImageMetadataDto {
    id: string;
    status: 'NOT_READY' | 'READY' | 'FAILED' | string;
    label: string;
    hash?: string | null;
    codec?: string | null;
    quality?: number | null;
    bandwidth?: 'HIGH' | 'MEDIUM' | 'LOW' | string | null;
}