import React from 'react';
import {Composition} from 'remotion';
import {Short, FPS} from './Main';
import {WithHook, HOOK_LEN} from './Hook';
const D = Math.ceil(52.15 * FPS);
export const Root = () => (<>
  <Composition id="V1" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'light'}} />
  <Composition id="V2" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'dark'}} />
  <Composition id="V3" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'overlay'}} />
  <Composition id="V2H" component={WithHook} durationInFrames={D + HOOK_LEN} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'dark'}} />
</>);
