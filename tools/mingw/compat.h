// Included before every C++ file by toolchain.cmake: standard headers that code written for Microsoft's library uses
// without including them, as its headers include each other.
// Windows 10's functions, which LLVM's MinGW leaves out unless asked.
#if !defined(_WIN32_WINNT) || _WIN32_WINNT < 0x0A00
#undef _WIN32_WINNT
#define _WIN32_WINNT 0x0A00
#endif

// M_PI, which MinGW leaves out of a strict C++ standard.
#ifndef _USE_MATH_DEFINES
#define _USE_MATH_DEFINES
#endif

#ifdef __cplusplus
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdlib>
#include <cstring>
#include <string>

// Newer than MinGW's d3d12.h.
#define D3D12_HEAP_TYPE_GPU_UPLOAD ((D3D12_HEAP_TYPE)5)
#endif
