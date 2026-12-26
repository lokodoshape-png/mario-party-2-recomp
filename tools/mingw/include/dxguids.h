// D3D12MemoryAllocator includes DirectX-Headers' dxguids.h where the compiler isn't Microsoft's, for __uuidof. MinGW's
// own d3d12.h declares its interfaces' GUIDs.
#include <d3d12.h>
#include <dxgi1_6.h>
