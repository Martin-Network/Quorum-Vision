export interface ImageDetailsDto {
    id: string;
    status: string;
    label: string;
    hash?: string | null;
    codec?: string | null;
    quality?: number | null;
    bandwidth?: string | null;
    thumbnailUrl: string;
}