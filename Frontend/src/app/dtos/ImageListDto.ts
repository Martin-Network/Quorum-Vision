import { ImageDetailsDto } from './ImageDetailsDto';

export interface ImageListDto {
    page: number;
    size: number;
    total: number;
    items: ImageDetailsDto[];
}