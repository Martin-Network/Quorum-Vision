export interface ImageListItemDto {
  id: string;
  status: string;   // READY, NOT_READY
  label: string;
  codec: string;
  quality: number;  // 25, 50, 75
  thumbnailUrl: string;

}
