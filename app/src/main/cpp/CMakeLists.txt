cmake_minimum_required(VERSION 3.22.1)
project("secure_core")

add_library(secure_core SHARED secure_core.cpp)

target_compile_options(secure_core PRIVATE
    -O3
    -fvisibility=hidden
    -ffunction-sections
    -fdata-sections
)

target_link_options(secure_core PRIVATE
    -Wl,--gc-sections
    -Wl,--strip-all
)

find_library(log-lib log)
target_link_libraries(secure_core ${log-lib})
