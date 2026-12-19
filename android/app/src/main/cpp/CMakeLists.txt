cmake_minimum_required(VERSION 3.22.1)
project(aulymusic_native)

add_library(auralis_stage SHARED stage/splitter.cpp stage/hrtf.cpp stage/tail.cpp stage/engine.cpp stage/stage_jni.cpp)
add_library(auralis_mixer SHARED fx/engine.cpp fx/engine_build.cpp fx/model.cpp fx/fx_jni.cpp
    fx/plugins/builtin.cpp fx/reverb/progenitor.cpp)
target_include_directories(auralis_mixer PRIVATE fx)
foreach(target auralis_stage auralis_mixer)
    target_compile_features(${target} PRIVATE cxx_std_17)
    target_compile_options(${target} PRIVATE -O3 -ffp-contract=fast -Wall -fvisibility=hidden)
    target_link_options(${target} PRIVATE "-Wl,-z,max-page-size=16384")
endforeach()
